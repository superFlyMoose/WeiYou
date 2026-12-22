package com.weiyou.mall.util;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.util.StringUtils;

/**
 * 令牌 Cookie 的写入和清除，避免各控制器重复写这段代码。
 *
 * 令牌 Cookie 一律 httpOnly，防止被脚本读取；SameSite 默认 Lax，同源 SSE 可用，跨站不携带。
 */
public final class CookieUtils {

    private CookieUtils() {
    }

    /**
     * 写入令牌 Cookie。
     *
     * @param name          cookie 名
     * @param value         cookie 值
     * @param maxAgeSeconds 有效期（秒），0 表示立即过期
     * @param httpOnly      是否禁止 JS 读取，令牌必须为 true
     * @param sameSite      SameSite 策略，Lax / Strict / None
     */
    public static void addTokenCookie(HttpServletResponse response, String name, String value,
                                      int maxAgeSeconds, boolean httpOnly, String sameSite) {
        Cookie cookie = new Cookie(name, value);
        cookie.setHttpOnly(httpOnly);
        cookie.setPath("/");
        cookie.setMaxAge(maxAgeSeconds);
        // SameSite 不是标准属性，只能通过 setAttribute 写入（Servlet 6 / Tomcat 10 支持）
        if (StringUtils.hasText(sameSite)) {
            cookie.setAttribute("SameSite", sameSite);
        }
        response.addCookie(cookie);
    }

    /** 清除令牌 Cookie，置空并设 maxAge=0 */
    public static void clearTokenCookie(HttpServletResponse response, String name) {
        Cookie cookie = new Cookie(name, "");
        cookie.setHttpOnly(true);
        cookie.setPath("/");
        cookie.setMaxAge(0);
        cookie.setAttribute("SameSite", "Lax");
        response.addCookie(cookie);
    }

    /** 读取请求中的 cookie 值 */
    public static String getCookie(HttpServletRequest request, String name) {
        if (request.getCookies() == null) {
            return null;
        }
        for (Cookie cookie : request.getCookies()) {
            if (name.equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }
}
