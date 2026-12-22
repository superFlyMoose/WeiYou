package com.weiyou.mall.module.infra.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.SetOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.util.List;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * TokenService 单元测试，验证多设备刷新令牌吊销和刷新令牌写入用户集合。
 */
@ExtendWith(MockitoExtension.class)
public class TokenServiceTest {

    @Mock
    private StringRedisTemplate redisTemplate;
    @Mock
    private ValueOperations<String, String> valueOps;
    @Mock
    private SetOperations<String, String> setOps;
    @Mock
    private com.weiyou.mall.util.JwtUtil jwtUtil;

    @InjectMocks
    private TokenService tokenService;

    @BeforeEach
    void setUp() {
        lenient().when(redisTemplate.opsForValue()).thenReturn(valueOps);
        lenient().when(redisTemplate.opsForSet()).thenReturn(setOps);
        lenient().when(jwtUtil.getAccessExpire()).thenReturn(1800L);
    }

    /** 多设备登录后，revokeByUser 应吊销该用户集合中的全部刷新令牌。 */
    @Test
    void revokeByUser_removesAllDeviceTokens() {
        String setKey = "auth:rt:set:user:1";
        when(setOps.members(setKey)).thenReturn(Set.of("rtA", "rtB"));
        lenient().when(valueOps.get("auth:rt:user:user:1")).thenReturn(null);

        tokenService.revokeByUser("user", 1L);

        verify(redisTemplate).delete("auth:rt:rtA");
        verify(redisTemplate).delete("auth:rt:rtB");
        verify(redisTemplate).delete(setKey);
    }

    /** createRefreshToken 需将刷新令牌记录到用户维度的集合。 */
    @Test
    void createRefreshToken_recordsToUserSet() {
        lenient().when(valueOps.get(any())).thenReturn(null);
        String rt = tokenService.createRefreshToken("user", 1L, List.of("U"), List.of());

        verify(setOps).add(eq("auth:rt:set:user:1"), eq(rt));
    }
}
