package com.weiyou.mall.util;

import com.weiyou.mall.util.CookieUtils;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.util.StringUtils;

/**
 * 令牌解析，统一访问令牌和刷新令牌的取值来源，兼顾多端和 SSE。
 *
 * 访问令牌优先级：Authorization: Bearer、token 请求头（旧前端）、
 * 查询参数 token（EventSource 不能设请求头）、Cookie access_token（同源场景）。
 * 刷新令牌优先取 Cookie refresh_token，没有时再取查询参数 refreshToken。
 */
public final class TokenResolver {

    /** 访问令牌 Cookie 名，httpOnly */
    public static final String ACCESS_COOKIE = "access_token";
    /** 刷新令牌 Cookie 名，httpOnly */
    public static final String REFRESH_COOKIE = "refresh_token";

    private TokenResolver() {
    }

    /**
     * 按 Authorization、token 头、查询参数、Cookie 的顺序取访问令牌，取不到返回 null。
     */
    public static String resolveAccessToken(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (StringUtils.hasText(header) && header.toLowerCase().startsWith("bearer ")) {
            return header.substring(7).trim();
        }
        // 兼容旧前端自己带的 token 头
        String legacy = request.getHeader("token");
        if (StringUtils.hasText(legacy)) {
            return legacy;
        }
        // EventSource 只能把令牌放在查询参数
        String query = request.getParameter("token");
        if (StringUtils.hasText(query)) {
            return query;
        }
        // 同源场景：cookie 中的访问令牌
        String cookie = CookieUtils.getCookie(request, ACCESS_COOKIE);
        if (StringUtils.hasText(cookie)) {
            return cookie;
        }
        return null;
    }

    /**
     * 先取 Cookie refresh_token，再取查询参数 refreshToken（兼容跨域开发）。
     */
    public static String resolveRefreshToken(HttpServletRequest request) {
        String cookie = CookieUtils.getCookie(request, REFRESH_COOKIE);
        if (StringUtils.hasText(cookie)) {
            return cookie;
        }
        String param = request.getParameter("refreshToken");
        if (StringUtils.hasText(param)) {
            return param;
        }
        return null;
    }
}
