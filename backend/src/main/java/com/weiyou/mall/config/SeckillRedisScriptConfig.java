package com.weiyou.mall.config;
import com.weiyou.mall.module.order.service.SeckillService;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.util.StreamUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * 秒杀扣减脚本配置，脚本内容在 lua/seckill_deduct.lua。
 *
 * 库存以纯字符串数字存储，脚本内 tonumber 直接解析；返回值是 1、0、-1、-2 之类的整数，
 * 用 DefaultRedisScript&lt;Long&gt; 映射成 Long 没有类型歧义。
 * Redis 不可用时脚本抛异常，由 SeckillService 捕获后切到 DB 预扣兜底。
 *
 * 启动时读成静态脚本文本：若只 setLocation，每次执行都会重新读 jar 内资源，
 * 高并发下与 getSha1() 的锁叠成串行点。
 */
@Configuration
public class SeckillRedisScriptConfig {

    @Bean
    public RedisScript<Long> seckillDeductScript() throws IOException {
        String lua = StreamUtils.copyToString(
                new ClassPathResource("lua/seckill_deduct.lua").getInputStream(), StandardCharsets.UTF_8);
        return new DefaultRedisScript<>(lua, Long.class);
    }

    @Bean
    public RedisScript<Long> seckillReleaseScript() throws IOException {
        String lua = StreamUtils.copyToString(
                new ClassPathResource("lua/seckill_release.lua").getInputStream(),
                StandardCharsets.UTF_8);
        return new DefaultRedisScript<>(lua, Long.class);
    }
}
