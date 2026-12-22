package com.weiyou.mall.service;

import com.weiyou.mall.common.BizException;
import com.weiyou.mall.common.ResultCode;
import com.weiyou.mall.module.infra.service.IdempotentService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

/**
 * IdempotentService 单元测试，验证令牌消费、重复提交拒绝和 Redis 异常降级。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class IdempotentServiceTest {

    @Mock
    private StringRedisTemplate stringRedisTemplate;
    @Mock
    private RedisScript<Long> idempotentConsumeScript;

    @InjectMocks
    private IdempotentService idempotentService;

    @Test
    void shouldPassOnFirstSubmit() {
        when(stringRedisTemplate.execute(eq(idempotentConsumeScript), anyList()))
                .thenReturn(1L);

        assertDoesNotThrow(() -> idempotentService.checkAndConsume("valid-token", "请勿重复提交"));
    }

    @Test
    void shouldRejectOnDuplicateSubmit() {
        // 脚本返回 0 表示令牌已被消费
        when(stringRedisTemplate.execute(eq(idempotentConsumeScript), anyList()))
                .thenReturn(0L);

        BizException ex = assertThrows(BizException.class,
                () -> idempotentService.checkAndConsume("used-token", "请勿重复提交"));
        assertEquals(ResultCode.REPEAT_SUBMIT.getCode(), ex.getCode());
    }

    @Test
    void shouldRejectWhenTokenMissing() {
        BizException ex = assertThrows(BizException.class,
                () -> idempotentService.checkAndConsume("  ", "请勿重复提交"));
        assertEquals(ResultCode.TOKEN_INVALID.getCode(), ex.getCode());
    }

    @Test
    void shouldPassWhenRedisDown() {
        // Redis 异常时降级放行
        when(stringRedisTemplate.execute(eq(idempotentConsumeScript), anyList()))
                .thenThrow(new RuntimeException("redis down"));

        assertDoesNotThrow(() -> idempotentService.checkAndConsume("any", "请勿重复提交"));
    }
}
