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

/**
 * 限流判定服务，@RateLimit 的真正逻辑放在这里，便于单独测试。
 *
 * 固定窗口算法：对 key 原子 INCR，首次请求设置窗口过期时间，计数超过 limit 即拒绝。
 * Redis 不可用时记日志放行；app.ratelimit.enabled=false 可整体关闭限流。
 */
@Service
public class RateLimiterService {

    private static final Logger log = LoggerFactory.getLogger(RateLimiterService.class);

    @Autowired
    private StringRedisTemplate stringRedisTemplate;
    @Autowired
    private RedisScript<Long> rateLimitScript;
    @Autowired(required = false)
    private RedisCircuitBreaker circuitBreaker;
    @Value("${app.ratelimit.enabled:true}")
    private boolean enabled;

    /**
     * 记一次请求，超过窗口上限抛限流异常。
     *
     * @param key     限流 key，已包含业务或用户维度
     * @param limit   窗口内允许的最大请求数
     * @param window  窗口长度（秒）
     * @param message 超限提示
     */
    public void tryAcquire(String key, int limit, int window, String message) {
        if (!enabled) {
            return;
        }
        try {
            Long count = circuitBreaker == null
                    ? stringRedisTemplate.execute(rateLimitScript,
                            List.of(RedisKeys.rateLimit(key)), String.valueOf(window))
                    : circuitBreaker.execute(() -> stringRedisTemplate.execute(
                            rateLimitScript, List.of(RedisKeys.rateLimit(key)),
                            String.valueOf(window)));
            if (count != null && count > limit) {
                throw new BizException(ResultCode.RATE_LIMITED, message);
            }
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            // Redis 不可用就放行，限流不能挡住正常下单
            log.warn("[ratelimit] redis unavailable, pass through, key={}", key);
        }
    }
}
