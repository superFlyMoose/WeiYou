package com.weiyou.mall.module.infra.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

/**
 * 轻量 Redis 熔断器，避免 Redis 故障时每个请求都等完整命令超时。
 *
 * 连续失败达到阈值后短路一段时间，业务层按既有降级路径处理。
 */
@Component
public class RedisCircuitBreaker {

    @Value("${app.redis.circuit.failure-threshold:3}")
    private int failureThreshold;

    @Value("${app.redis.circuit.open-ms:10000}")
    private long openMs;

    private final AtomicInteger consecutiveFailures = new AtomicInteger();
    private final AtomicLong openUntil = new AtomicLong();

    /**
     * 执行 Redis 操作，熔断打开期间直接抛异常。
     *
     * @param operation 待执行的 Redis 操作
     * @return 操作返回值
     */
    public <T> T execute(Supplier<T> operation) {
        long now = System.currentTimeMillis();
        if (now < openUntil.get()) {
            throw new RedisCircuitOpenException();
        }
        try {
            T result = operation.get();
            consecutiveFailures.set(0);
            return result;
        } catch (RuntimeException e) {
            if (consecutiveFailures.incrementAndGet() >= failureThreshold) {
                openUntil.set(now + openMs);
                consecutiveFailures.set(0);
            }
            throw e;
        }
    }

    /** 执行无返回值的 Redis 操作 */
    public void execute(Runnable operation) {
        execute(() -> {
            operation.run();
            return null;
        });
    }

    /** Redis 熔断器处于打开状态时抛出 */
    public static class RedisCircuitOpenException extends RuntimeException {
        public RedisCircuitOpenException() {
            super("Redis circuit is open");
        }
    }
}
