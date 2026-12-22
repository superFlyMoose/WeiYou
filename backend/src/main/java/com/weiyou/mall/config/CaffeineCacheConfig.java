package com.weiyou.mall.config;
import com.weiyou.mall.module.infra.service.CacheService;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.TimeUnit;

/**
 * L1 本地缓存配置，Caffeine 做进程内缓存，与 Redis 组成两级缓存。
 *
 * 读取顺序是 L1、L2、DB，写入时两层同时写（见 {@link com.weiyou.mall.module.infra.service.CacheService}）。
 * 所有 key 共用同一个 expireAfterWrite：L1 只放热点数据，写操作会同步失效，
 * 即使 L1 比 L2 晚过期也只会短暂残留，不会长期脏数据，不值得为逐 key TTL 增加复杂度。
 */
@Configuration
public class CaffeineCacheConfig {

    /** L1 缓存过期时间（秒），默认 120 */
    @Value("${app.cache.l1.ttl-seconds:120}")
    private long l1TtlSeconds;

    /** L1 最大条目数，防止单实例内存被打满 */
    @Value("${app.cache.l1.max-size:2000}")
    private long l1MaxSize;

    @Bean
    public Cache<String, Object> l1Cache() {
        return Caffeine.newBuilder()
                .maximumSize(l1MaxSize)
                .expireAfterWrite(l1TtlSeconds, TimeUnit.SECONDS)
                .recordStats()
                .build();
    }
}
