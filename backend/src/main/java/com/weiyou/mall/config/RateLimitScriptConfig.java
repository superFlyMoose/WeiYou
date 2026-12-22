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
 * 限流脚本配置，脚本内容在 lua/ratelimit.lua。
 *
 * 脚本把 INCR 和首次设置过期放在一起执行，分开写的话并发下计数 key 可能一直不过期。
 * 计数以纯字符串存储，DefaultRedisScript&lt;Long&gt; 直接映射脚本返回的整数。
 *
 * 启动时读成静态脚本文本：若只 setLocation，DefaultRedisScript.getScriptAsString()
 * 每次执行都会重新读 jar 内资源，高并发下与 getSha1() 的锁叠成串行点。
 */
@Configuration
public class RateLimitScriptConfig {

    @Bean
    public RedisScript<Long> rateLimitScript() throws IOException {
        String lua = StreamUtils.copyToString(
                new ClassPathResource("lua/ratelimit.lua").getInputStream(), StandardCharsets.UTF_8);
        return new DefaultRedisScript<>(lua, Long.class);
    }
}
