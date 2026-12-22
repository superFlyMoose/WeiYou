package com.weiyou.mall.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * WebMvc 配置，只注册上传文件的静态资源映射：/files/** 指向本地 ./upload/ 目录。
 *
 * 认证和授权已交给 Spring Security（SecurityConfig 加 JwtAuthenticationFilter），这里不再挂拦截器。
 */
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/files/**")
                .addResourceLocations("file:./upload/");
    }
}
