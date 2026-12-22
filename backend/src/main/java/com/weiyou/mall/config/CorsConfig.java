package com.weiyou.mall.config;

import org.springframework.context.annotation.Configuration;

/**
 * CORS 配置占位类，实际配置在 {@link SecurityConfig#corsConfigurationSource}。
 *
 * CORS 交给 Spring Security 的 CorsFilter 先行处理，保证 401/403 响应也带 CORS 头，
 * 这里不再注册额外的 CORS 过滤器。
 */
@Configuration
public class CorsConfig {
}
