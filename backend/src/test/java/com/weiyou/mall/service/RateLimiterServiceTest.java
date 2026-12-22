package com.weiyou.mall.service;

import com.weiyou.mall.common.BizException;
import com.weiyou.mall.common.ResultCode;
import com.weiyou.mall.module.infra.service.RateLimiterService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

/**
 * RateLimiterService 单元测试，验证限流放行、超限拒绝和 Redis 异常降级。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RateLimiterServiceTest {

    @Mock
    private StringRedisTemplate stringRedisTemplate;
    @Mock
    private RedisScript<Long> rateLimitScript;

    @InjectMocks
    private RateLimiterService rateLimiterService;

    @BeforeEach
    void setUp() {
        // 单元测试无 Spring，需手动打开限流开关
        ReflectionTestUtils.setField(rateLimiterService, "enabled", true);
    }

    @Test
    void shouldPassWhenCountWithinLimit() {
        // 计数达到上限，放行
        when(stringRedisTemplate.execute(eq(rateLimitScript), anyList(), any()))
                .thenReturn(5L);

        assertDoesNotThrow(() -> rateLimiterService.tryAcquire("k", 5, 1, "太快了"));
    }

    @Test
    void shouldRejectWhenCountExceedsLimit() {
        // 计数超过上限，抛限流异常
        when(stringRedisTemplate.execute(eq(rateLimitScript), anyList(), any()))
                .thenReturn(6L);

        BizException ex = assertThrows(BizException.class,
                () -> rateLimiterService.tryAcquire("k", 5, 1, "太快了"));
        assertEquals(ResultCode.RATE_LIMITED.getCode(), ex.getCode());
        assertEquals("太快了", ex.getMessage());
    }

    @Test
    void shouldPassWhenRedisDown() {
        // Redis 执行异常时降级放行
        when(stringRedisTemplate.execute(eq(rateLimitScript), anyList(), any()))
                .thenThrow(new RuntimeException("redis down"));

        assertDoesNotThrow(() -> rateLimiterService.tryAcquire("k", 5, 1, "太快了"));
    }
}
