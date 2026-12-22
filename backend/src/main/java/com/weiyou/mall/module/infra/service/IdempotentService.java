package com.weiyou.mall.module.infra.service;

import com.weiyou.mall.common.BizException;
import com.weiyou.mall.common.RedisKeys;
import com.weiyou.mall.common.ResultCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * 幂等判定服务，实现 @Idempotent 的令牌消费逻辑。
 *
 * 令牌用 Lua 脚本原子地判断并删除，同一个 token 只能通过一次，
 * 可拦住连点和网络重试。Redis 不可用时记日志放行，不阻断业务。
 */
@Service
public class IdempotentService {

    private static final Logger log = LoggerFactory.getLogger(IdempotentService.class);

    @Autowired
    private StringRedisTemplate stringRedisTemplate;
    @Autowired
    private RedisScript<Long> idempotentConsumeScript;
    @Autowired(required = false)
    private RedisCircuitBreaker circuitBreaker;

    /** 幂等令牌有效期（秒），归还令牌时按同样 TTL 写回 */
    @Value("${app.idempotent.token-ttl:300}")
    private int tokenTtl;

    /**
     * 校验并消费幂等令牌。
     *
     * @param token   请求头中的幂等令牌
     * @param message 重复提交时的提示语
     */
    public void checkAndConsume(String token, String message) {
        if (token == null || token.isBlank()) {
            throw new BizException(ResultCode.TOKEN_INVALID, "缺少幂等令牌");
        }
        try {
            Long result = circuitBreaker == null
                    ? stringRedisTemplate.execute(idempotentConsumeScript,
                            List.of(RedisKeys.idempotentToken(token)))
                    : circuitBreaker.execute(() -> stringRedisTemplate.execute(
                            idempotentConsumeScript,
                            List.of(RedisKeys.idempotentToken(token))));
            if (result == null || result == 0) {
                // 0 = 令牌已消费或从未签发（重复提交 / 伪造）
                throw new BizException(ResultCode.REPEAT_SUBMIT, message);
            }
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            // Redis 不可用，降级放行
            log.warn("[idempotent] redis unavailable, pass through");
        }
    }

    /**
     * 业务失败时仅在 key 不存在时归还令牌，避免并发请求把已消费状态重新写回。
     */
    public void restore(String token) {
        if (token == null || token.isBlank()) {
            return;
        }
        try {
            Runnable restore = () -> stringRedisTemplate.opsForValue()
                    .setIfAbsent(RedisKeys.idempotentToken(token), "1", tokenTtl, TimeUnit.SECONDS);
            if (circuitBreaker == null) {
                restore.run();
            } else {
                circuitBreaker.execute(restore);
            }
        } catch (Exception e) {
            log.warn("[idempotent] restore token failed");
        }
    }
}
