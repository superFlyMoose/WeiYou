package com.weiyou.mall.module.user.controller;

import com.weiyou.mall.common.BizException;
import com.weiyou.mall.common.Result;
import com.weiyou.mall.common.ResultCode;
import com.weiyou.mall.security.LoginPrincipal;
import com.weiyou.mall.module.infra.service.TokenService;
import com.weiyou.mall.util.CookieUtils;
import com.weiyou.mall.util.JwtUtil;
import com.weiyou.mall.util.TokenResolver;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 认证相关端点：刷新令牌、登出
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    @Autowired
    private TokenService tokenService;
    @Autowired
    private JwtUtil jwtUtil;

    /**
     * 用刷新令牌换新的访问令牌，同时轮换刷新令牌，旧的立即失效。
     * 刷新令牌优先取 httpOnly Cookie，兼容开发环境从参数传入。
     */
    @PostMapping("/refresh")
    public Result<Map<String, Object>> refresh(HttpServletRequest request,
                                                HttpServletResponse response,
                                                @RequestParam(required = false) String refreshToken) {
        String rt = (refreshToken != null && !refreshToken.isEmpty())
                ? refreshToken : TokenResolver.resolveRefreshToken(request);
        String value = tokenService.refresh(rt);
        if (value == null) {
            throw new BizException(ResultCode.UNAUTHORIZED, "刷新令牌无效或已过期");
        }
        String[] p = value.split(":", 4);
        String type = p[0];
        Long id = Long.parseLong(p[1]);
        List<String> roles = p[2].isEmpty() ? Collections.emptyList() : Arrays.asList(p[2].split(","));
        List<String> perms = p[3].isEmpty() ? Collections.emptyList() : Arrays.asList(p[3].split(","));

        // 先吊销旧的，再签发新的一对
        tokenService.revokeRefreshToken(rt);
        tokenService.revokeByUser(type, id);
        String newRefreshToken = tokenService.createRefreshToken(type, id, roles, perms);
        String accessToken = jwtUtil.createAccessToken(type, id, roles, perms,
                tokenService.getTokenVersion(type, id));

        // 刷新令牌放 httpOnly Cookie 防 XSS，访问令牌也写一份供同源 SSE 使用
        CookieUtils.addTokenCookie(response, TokenResolver.REFRESH_COOKIE, newRefreshToken,
                (int) tokenService.getRefreshExpire(), true, "Lax");
        CookieUtils.addTokenCookie(response, TokenResolver.ACCESS_COOKIE, accessToken,
                (int) jwtUtil.getAccessExpire(), true, "Lax");

        Map<String, Object> map = new HashMap<>();
        map.put("accessToken", accessToken);
        map.put("refreshToken", newRefreshToken);
        map.put("tokenType", "Bearer");
        map.put("expiresIn", jwtUtil.getAccessExpire());
        return Result.success(map);
    }

    /**
     * 登出：访问令牌进黑名单，同时吊销刷新令牌。
     */
    @PostMapping("/logout")
    public Result<Void> logout(HttpServletRequest request, HttpServletResponse response,
                              @RequestParam(required = false) String refreshToken) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof LoginPrincipal)) {
            throw new BizException(ResultCode.UNAUTHORIZED, "未登录或登录已过期");
        }
        LoginPrincipal principal = (LoginPrincipal) authentication.getPrincipal();
        String accessToken = TokenResolver.resolveAccessToken(request);
        String rt = (refreshToken != null && !refreshToken.isEmpty())
                ? refreshToken : TokenResolver.resolveRefreshToken(request);
        tokenService.logout(accessToken, principal.getType(), principal.getId(), rt);

        // 清除客户端令牌 Cookie
        CookieUtils.clearTokenCookie(response, TokenResolver.ACCESS_COOKIE);
        CookieUtils.clearTokenCookie(response, TokenResolver.REFRESH_COOKIE);
        return Result.success();
    }
}
