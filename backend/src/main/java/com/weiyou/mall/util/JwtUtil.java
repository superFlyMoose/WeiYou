package com.weiyou.mall.util;
import com.weiyou.mall.module.infra.service.TokenService;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * JWT 生成与解析。
 *
 * 访问令牌默认 30 分钟，带 type / id / roles / perms，另有 jti（退出黑名单用）
 * 和 tv（令牌版本号，改密踢人用）。刷新令牌是随机串，存 Redis，默认 7 天，见 TokenService。
 * 密钥必须 32 字节以上，启动时校验。
 */
@Component
public class JwtUtil {

    private static final Logger log = LoggerFactory.getLogger(JwtUtil.class);

    /** 与 application.yml 的 jwt.secret 默认值一致，只用于启动告警 */
    private static final String DEV_DEFAULT_SECRET = "dev-only-jwt-secret-override-with-env-32+";

    @Value("${jwt.secret}")
    private String secret;

    /** 访问令牌有效期（秒），默认 30 分钟 */
    @Value("${jwt.access-expire:1800}")
    private Long accessExpire;

    /** 兼容旧字段（历史单令牌有效期） */
    @Value("${jwt.expire:86400}")
    private Long expire;

    private SecretKey getKey() {
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * 解析器线程安全，启动时构建一次复用。
     * 每次请求 new parser 会触发 jjwt 的 ServiceLoader 扫描嵌套 jar，高并发下形成全局锁。
     */
    private JwtParser jwtParser;

    /**
     * 启动时校验密钥长度，HS256 要求 256 位，不足直接启动失败。
     */
    @PostConstruct
    public void validateSecret() {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException(
                    "JWT_SECRET 长度必须 ≥ 32 字节（HS256 需 256 位密钥）。请通过环境变量 JWT_SECRET 注入强随机密钥，切勿使用弱密钥或留空。");
        }
        if (DEV_DEFAULT_SECRET.equals(secret)) {
            log.warn("当前使用 application.yml 中的默认开发密钥，生产环境必须通过环境变量 JWT_SECRET 注入独立强密钥。");
        }
        this.jwtParser = Jwts.parserBuilder().setSigningKey(getKey()).build();
    }

    /**
     * 生成访问令牌，claims 里放角色、权限标识以及 jti / tv。
     *
     * @param tokenVersion 令牌版本号，取自 Redis auth:tv:{type}:{id}，改动密码后自增使旧令牌失效
     */
    public String createAccessToken(String type, Long id, List<String> roles, List<String> perms, long tokenVersion) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("type", type);
        claims.put("id", id);
        claims.put("roles", roles == null ? Collections.emptyList() : roles);
        claims.put("perms", perms == null ? Collections.emptyList() : perms);
        // jti 用于退出黑名单，tv 用于改密踢人
        claims.put("jti", UUID.randomUUID().toString());
        claims.put("tv", tokenVersion);
        Date now = new Date();
        Date expiration = new Date(now.getTime() + accessExpire * 1000);
        return Jwts.builder()
                .setClaims(claims)
                .setIssuedAt(now)
                .setExpiration(expiration)
                .signWith(getKey(), SignatureAlgorithm.HS256)
                .compact();
    }

    /**
     * 旧版单令牌，只放 type 和 id，不含角色、jti、tv；校验侧对缺失声明做了兼容。
     */
    public String createToken(String type, Long id) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("type", type);
        claims.put("id", id);
        Date now = new Date();
        Date expiration = new Date(now.getTime() + expire * 1000);
        return Jwts.builder()
                .setClaims(claims)
                .setIssuedAt(now)
                .setExpiration(expiration)
                .signWith(getKey(), SignatureAlgorithm.HS256)
                .compact();
    }

    /** 解析并校验签名，失败抛 JwtException */
    public Claims parseToken(String token) {
        return jwtParser.parseClaimsJws(token).getBody();
    }

    public String getType(String token) {
        return parseToken(token).get("type", String.class);
    }

    public Long getId(String token) {
        return parseToken(token).get("id", Long.class);
    }

    @SuppressWarnings("unchecked")
    public List<String> getRoles(String token) {
        List<String> list = parseToken(token).get("roles", List.class);
        return list == null ? Collections.emptyList() : list;
    }

    @SuppressWarnings("unchecked")
    public List<String> getPerms(String token) {
        List<String> list = parseToken(token).get("perms", List.class);
        return list == null ? Collections.emptyList() : list;
    }

    /** 读取 jti，用于退出黑名单；旧令牌没有该声明时返回 null */
    public String getJti(String token) {
        try {
            return parseToken(token).get("jti", String.class);
        } catch (Exception e) {
            return null;
        }
    }

    /** 读取令牌版本号，旧令牌没有该声明时返回 null，跳过版本校验 */
    public Long getTokenVersion(String token) {
        try {
            return parseToken(token).get("tv", Long.class);
        } catch (Exception e) {
            return null;
        }
    }

    /** 读取过期时间，用于计算黑名单 TTL */
    public Date getExpiration(String token) {
        return parseToken(token).getExpiration();
    }

    public long getAccessExpire() {
        return accessExpire;
    }
}
