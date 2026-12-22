package com.weiyou.mall.module.infra.service;

import com.github.benmanes.caffeine.cache.Cache;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.Executor;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;

/**
 * CacheService 单元测试，验证 L1 缓存返回副本和延迟双删提交线程池。
 */
@ExtendWith(MockitoExtension.class)
public class CacheServiceTest {

    @Mock
    private RedisTemplate<String, Object> redisTemplate;
    @Mock
    private Cache<String, Object> l1Cache;
    @Mock
    private Executor cacheEvictExecutor;
    @Mock
    private ValueOperations<String, Object> valueOps;

    @InjectMocks
    private CacheService cacheService;

    @BeforeEach
    void setUp() {
        lenient().when(redisTemplate.opsForValue()).thenReturn(valueOps);
    }

    /** get 返回的对象必须是新实例，调用方修改不能污染 L1 缓存。 */
    @Test
    void getReturnsCopy_notSameReference() {
        Map<String, Object> stored = new LinkedHashMap<>();
        stored.put("k", "v");
        when(l1Cache.getIfPresent("key")).thenReturn(stored);

        Map<?, ?> result = cacheService.get("key", Map.class);

        assertNotNull(result);
        assertNotSame(stored, result, "L1 命中应返回拷贝，避免调用方修改污染缓存");
    }

    /** 无事务时 delayDoubleDelete 应提交到专用线程池执行。 */
    @Test
    void delayDoubleDelete_submitsToExecutor() {
        cacheService.delayDoubleDelete("key");

        verify(cacheEvictExecutor).execute(any(Runnable.class));
    }
}
