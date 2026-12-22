package com.weiyou.mall.module.infra.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.benmanes.caffeine.cache.Cache;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;

/**
 * 多级缓存封装：L1 是进程内 Caffeine，L2 是 Redis，读按 L1、L2 顺序查找，写时两级一起写。
 *
 * Redis 不可用时读返回 null 让业务回查 DB，写和删只记日志，应用不依赖 Redis 也能跑。
 * 写库后走延迟双删收敛缓存，删除动作在事务提交后提交给专用线程池执行。
 */
@Service
public class CacheService {

    private static final Logger log = LoggerFactory.getLogger(CacheService.class);

    @Autowired
    private RedisTemplate<String, Object> redisTemplate;
    @Autowired(required = false)
    private RedisCircuitBreaker circuitBreaker;

    /** L1 本地缓存，进程内内存，不参与降级 */
    @Autowired
    private Cache<String, Object> l1Cache;

    /** 缓存失效专用线程池，双删里的 sleep 不占请求线程 */
    @Autowired
    @Qualifier("cacheEvictExecutor")
    private Executor cacheEvictExecutor;

    private final ObjectMapper om = new ObjectMapper();

    /**
     * 读缓存，L1 未命中再查 L2，L2 命中后回填 L1，两级都没有返回 null 由调用方查库。
     */
    @SuppressWarnings("unchecked")
    public <T> T get(String key, Class<T> type) {
        Object l1 = l1Cache.getIfPresent(key);
        if (l1 != null) {
            return convert(l1, type);
        }
        try {
            Object l2 = redis(() -> redisTemplate.opsForValue().get(key), null);
            if (l2 != null) {
                l1Cache.put(key, l2);
                return convert(l2, type);
            }
        } catch (Exception e) {
            log.warn("[cache] L2 get failed, degrade to db, key={}", key);
        }
        return null;
    }

    /**
     * 读缓存，按 TypeReference 还原泛型。取 List、Map 这类集合时用它，
     * 直接传 Class 会因泛型擦除拿到 List&lt;LinkedHashMap&gt;。
     */
    @SuppressWarnings("unchecked")
    public <T> T get(String key, TypeReference<T> typeRef) {
        Object l1 = l1Cache.getIfPresent(key);
        if (l1 != null) {
            return convert(l1, typeRef);
        }
        try {
            Object l2 = redis(() -> redisTemplate.opsForValue().get(key), null);
            if (l2 != null) {
                l1Cache.put(key, l2);
                return convert(l2, typeRef);
            }
        } catch (Exception e) {
            log.warn("[cache] L2 get failed, degrade to db, key={}", key);
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private <T> T convert(Object o, Class<T> type) {
        // 经 Jackson 转换出副本，既处理 L2 的 LinkedHashMap，也避免调用方改到 L1 里的同一对象
        try {
            return om.convertValue(o, type);
        } catch (Exception e) {
            log.warn("[cache] convert failed, value class={}", o.getClass().getName());
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private <T> T convert(Object o, TypeReference<T> typeRef) {
        try {
            return om.convertValue(o, typeRef);
        } catch (Exception e) {
            log.warn("[cache] convert(TypeRef) failed, value class={}", o.getClass().getName());
            return null;
        }
    }

    /**
     * 写缓存，L1 与 L2 同时写。L1 的过期由 Caffeine 配置统一控制，L2 用传入的 ttlSeconds。
     */
    public void set(String key, Object value, long ttlSeconds) {
        if (value != null) {
            l1Cache.put(key, value);
        }
        try {
            redis(() -> {
                redisTemplate.opsForValue().set(key, value, ttlSeconds, TimeUnit.SECONDS);
                return null;
            }, null);
        } catch (Exception e) {
            log.warn("[cache] L2 set failed, skip, key={}", key);
        }
    }

    public void delete(String key) {
        l1Cache.invalidate(key);
        try {
            redis(() -> redisTemplate.delete(key), false);
        } catch (Exception e) {
            log.warn("[cache] L2 delete failed, skip, key={}", key);
        }
    }

    /**
     * 先删 L1/L2，间隔 500ms 再删一次，盖住并发读把旧值回填回来的时间窗。
     */
    private void doDoubleDelete(String key) {
        try {
            l1Cache.invalidate(key);
            redis(() -> redisTemplate.delete(key), false);
            Thread.sleep(500);
            l1Cache.invalidate(key);
            redis(() -> redisTemplate.delete(key), false);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            log.warn("[cache] delayDoubleDelete failed, key={}", key);
        }
    }

    /**
     * 有事务时注册 afterCommit 再执行，无事务直接丢给线程池，保证删除发生在 DB 写提交之后。
     */
    private void submitAfterCommit(Runnable task) {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    cacheEvictExecutor.execute(task);
                }

                @Override
                public void afterCompletion(int status) {
                    // 回滚时 DB 没变，不用删
                }
            });
        } else {
            cacheEvictExecutor.execute(task);
        }
    }

    /**
     * 延迟双删（单 key），更新或删除 DB 数据后调用。
     *
     * @param key 缓存 key
     */
    public void delayDoubleDelete(String key) {
        submitAfterCommit(() -> doDoubleDelete(key));
    }

    /**
     * 按前缀批量失效，用 SCAN 而不是 KEYS，避免阻塞 Redis。
     * 列表缓存的 key 带分页参数，没法逐条枚举，只能按前缀清。
     */
    public void deleteByPattern(String prefix) {
        try {
            redis(() -> redisTemplate.execute((RedisCallback<Void>) connection -> {
                ScanOptions options = ScanOptions.scanOptions().match(prefix + "*").count(100).build();
                Cursor<byte[]> cursor = connection.scan(options);
                try {
                    while (cursor.hasNext()) {
                        byte[] raw = cursor.next();
                        String k = new String(raw, StandardCharsets.UTF_8);
                        l1Cache.invalidate(k);
                        connection.del(raw);
                    }
                } finally {
                    cursor.close();
                }
                return null;
            }), null);
        } catch (Exception e) {
            log.warn("[cache] deleteByPattern failed, prefix={}", prefix);
        }
    }

    /** 按前缀延迟双删，用于列表类缓存的一致性兜底 */
    public void delayDoubleDeleteByPattern(String prefix) {
        submitAfterCommit(() -> {
            try {
                deleteByPattern(prefix);
                Thread.sleep(500);
                deleteByPattern(prefix);
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
            } catch (Exception e) {
                log.warn("[cache] delayDoubleDeleteByPattern failed, prefix={}", prefix);
            }
        });
    }

    private <T> T redis(java.util.function.Supplier<T> operation, T fallback) {
        try {
            return circuitBreaker == null ? operation.get() : circuitBreaker.execute(operation);
        } catch (Exception e) {
            return fallback;
        }
    }
}
