package com.weiyou.mall.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.util.StreamUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * 幂等令牌消费脚本配置，脚本内容在 lua/idempotent_consume.lua。
 *
 * 判断令牌存在和删除放在同一段 Lua 里执行，避免并发下两个请求都读到令牌还在。
 * 效果等同 Redis 6.2 的 GETDEL，同时兼容更低版本。
 *
 * 启动时读成静态脚本文本：若只 setLocation，每次执行都会重新读 jar 内资源，
 * 高并发下与 getSha1() 的锁叠成串行点。
 */
@Configuration
public class IdempotentScriptConfig {

    @Bean
    public RedisScript<Long> idempotentConsumeScript() throws IOException {
        String lua = StreamUtils.copyToString(
                new ClassPathResource("lua/idempotent_consume.lua").getInputStream(), StandardCharsets.UTF_8);
        return new DefaultRedisScript<>(lua, Long.class);
    }
}
