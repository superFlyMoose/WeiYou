package com.weiyou.mall.module.infra.controller;

import com.weiyou.mall.common.RedisKeys;
import com.weiyou.mall.common.Result;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Collections;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * 幂等令牌发放接口（C 端）。
 *
 * 前端进入表单页时先调用 {@code GET /api/c/idempotent/token} 领取令牌，
 * 提交时放进请求头 {@code Idempotent-Token}，由切面原子消费。
 */
@RestController
@RequestMapping("/api/c/idempotent")
public class IdempotentController {

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Value("${app.idempotent.token-ttl:300}")
    private int tokenTtl;

    /** 签发一个幂等令牌，写入 Redis 后返回给前端 */
    @GetMapping("/token")
    public Result<Map<String, String>> token() {
        String token = UUID.randomUUID().toString().replace("-", "");
        try {
            stringRedisTemplate.opsForValue().set(RedisKeys.idempotentToken(token), "1", tokenTtl, TimeUnit.SECONDS);
        } catch (Exception e) {
            return Result.error("获取幂等令牌失败，请稍后重试");
        }
        return Result.success(Collections.singletonMap("token", token));
    }
}
