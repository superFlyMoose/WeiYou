package com.weiyou.mall.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 已废弃的 JWT 拦截器，已被 Spring Security 的 JwtAuthenticationFilter 取代。
 *
 * @deprecated 不再注册到拦截器链，仅保留文件作迁移说明
 */
@Deprecated
@Component
public class JwtInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        // 认证逻辑已迁移至 JwtAuthenticationFilter（Spring Security）
        return true;
    }
}
