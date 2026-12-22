package com.weiyou.mall.module.infra.service;

import com.weiyou.mall.util.JwtUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * 令牌服务，在无状态 JWT 之上补一层 Redis 记录，用于吊销和改密踢人。
 *
 * Redis 结构：auth:rt:{rt} 存刷新令牌对应的身份，auth:rt:set:{type}:{id} 存该用户全部刷新令牌，
 * auth:black:{jti} 是访问令牌黑名单，auth:tv:{type}:{id} 是令牌版本号。
 */
@Service
public class TokenService {

    private static final String RT_PREFIX = "auth:rt:";
    private static final String USER_RT_PREFIX = "auth:rt:user:";
    private static final String BLACKLIST_PREFIX = "auth:black:";
    private static final String TOKEN_VERSION_PREFIX = "auth:tv:";
    /** 用户维度刷新令牌集合，支持多设备一起吊销 */
    private static final String USER_RT_SET_PREFIX = "auth:rt:set:";

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Autowired
    private JwtUtil jwtUtil;
    @Autowired(required = false)
    private RedisCircuitBreaker circuitBreaker;

    /** 刷新令牌有效期（秒），默认 7 天 */
    @Value("${jwt.refresh-expire:604800}")
    private long refreshExpire;

    public long getRefreshExpire() {
        return refreshExpire;
    }

    /**
     * 创建刷新令牌并写入 Redis，同时记到用户维度的集合，登出时按用户整批吊销。
     */
    public String createRefreshToken(String type, Long id, java.util.List<String> roles, java.util.List<String> perms) {
        String rt = UUID.randomUUID().toString().replace("-", "");
        String value = type + ":" + id + ":" + String.join(",", roles) + ":" + String.join(",", perms);
        redis(() -> {
            redisTemplate.opsForValue().set(RT_PREFIX + rt, value, refreshExpire, TimeUnit.SECONDS);
            redisTemplate.opsForValue().set(USER_RT_PREFIX + type + ":" + id, rt,
                    refreshExpire, TimeUnit.SECONDS);
            redisTemplate.opsForSet().add(USER_RT_SET_PREFIX + type + ":" + id, rt);
            redisTemplate.expire(USER_RT_SET_PREFIX + type + ":" + id, refreshExpire, TimeUnit.SECONDS);
            return null;
        }, null);
        return rt;
    }

    /**
     * 校验刷新令牌，返回存储的 "type:id:rolesCsv:permsCsv"，无效或过期返回 null。
     */
    public String refresh(String rt) {
        if (rt == null || rt.isEmpty()) {
            return null;
        }
        return redis(() -> redisTemplate.opsForValue().get(RT_PREFIX + rt), null);
    }

    /** 吊销指定的刷新令牌 */
    public void revokeRefreshToken(String rt) {
        if (rt != null && !rt.isEmpty()) {
            redis(() -> redisTemplate.delete(RT_PREFIX + rt), false);
        }
    }

    /** 吊销某用户的全部刷新令牌，登出和改密时调用 */
    public void revokeByUser(String type, Long id) {
        String setKey = USER_RT_SET_PREFIX + type + ":" + id;
        // 按集合把该用户所有设备一并吊销
        java.util.Set<String> rts = redis(
                () -> redisTemplate.opsForSet().members(setKey), null);
        if (rts != null) {
            for (String r : rts) {
                redis(() -> redisTemplate.delete(RT_PREFIX + r), false);
            }
        }
        redis(() -> redisTemplate.delete(setKey), false);
        // 单指针是旧路径，也要清掉
        String userRtKey = USER_RT_PREFIX + type + ":" + id;
        String current = redis(() -> redisTemplate.opsForValue().get(userRtKey), null);
        if (current != null) {
            redis(() -> redisTemplate.delete(RT_PREFIX + current), false);
        }
        redis(() -> redisTemplate.delete(userRtKey), false);
    }

    /**
     * 把访问令牌加入黑名单，TTL 取令牌剩余有效期，到期自动清理。
     */
    public void blacklist(String jti, long ttlSeconds) {
        if (jti == null || ttlSeconds <= 0) {
            return;
        }
        redis(() -> {
            redisTemplate.opsForValue().set(BLACKLIST_PREFIX + jti, "1",
                    ttlSeconds, TimeUnit.SECONDS);
            return null;
        }, null);
    }

    /** 访问令牌是否已在黑名单 */
    public boolean isBlacklisted(String jti) {
        if (jti == null) {
            return false;
        }
        return Boolean.TRUE.equals(redis(
                () -> redisTemplate.hasKey(BLACKLIST_PREFIX + jti), false));
    }

    /**
     * 读取当前令牌版本号，没有记录返回 0。
     */
    public long getTokenVersion(String type, Long id) {
        String v = redis(() -> redisTemplate.opsForValue()
                .get(TOKEN_VERSION_PREFIX + type + ":" + id), null);
        return v == null ? 0L : Long.parseLong(v);
    }

    /**
     * 版本号自增，让该用户已签发的访问令牌全部失效，改密或强制下线时调用。
     *
     * @return 新版本号
     */
    public long bumpTokenVersion(String type, Long id) {
        Long v = redis(() -> redisTemplate.opsForValue()
                .increment(TOKEN_VERSION_PREFIX + type + ":" + id), null);
        return v == null ? 1L : v;
    }

    /**
     * 登出：访问令牌进黑名单，同时吊销刷新令牌。
     *
     * @param accessToken  当前请求的访问令牌，为 null 时只吊销刷新令牌
     * @param type         user 或 admin
     * @param refreshToken 刷新令牌，可为 null
     */
    public void logout(String accessToken, String type, Long id, String refreshToken) {
        if (accessToken != null && !accessToken.isEmpty()) {
            try {
                String jti = jwtUtil.getJti(accessToken);
                java.util.Date exp = jwtUtil.getExpiration(accessToken);
                if (jti != null && exp != null) {
                    long ttl = (exp.getTime() - System.currentTimeMillis()) / 1000;
                    blacklist(jti, ttl);
                }
            } catch (Exception ignored) {
                // 解析失败不阻塞登出
            }
        }
        revokeRefreshToken(refreshToken);
        revokeByUser(type, id);
    }

    private <T> T redis(Supplier<T> operation, T fallback) {
        try {
            return circuitBreaker == null ? operation.get() : circuitBreaker.execute(operation);
        } catch (Exception e) {
            return fallback;
        }
    }
}
