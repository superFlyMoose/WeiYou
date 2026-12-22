package com.weiyou.mall.module.user.controller;

import com.weiyou.mall.common.Result;
import com.weiyou.mall.vo.UserVO;
import com.weiyou.mall.module.infra.service.TokenService;
import com.weiyou.mall.module.user.service.UserService;
import com.weiyou.mall.util.CookieUtils;
import com.weiyou.mall.util.JwtUtil;
import com.weiyou.mall.util.TokenResolver;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

/**
 * C 端用户接口：注册登录、登出、资料和密码修改。
 */
@RestController
@RequestMapping("/api/c/user")
public class UserController {

    @Autowired
    private UserService userService;
    @Autowired
    private JwtUtil jwtUtil;
    @Autowired
    private TokenService tokenService;

    @PostMapping("/register")
    public Result<Void> register(@RequestParam String loginName,
                                 @RequestParam String password,
                                 @RequestParam(required = false) String nickName) {
        userService.register(loginName, password, nickName);
        return Result.success();
    }

    @PostMapping("/login")
    public Result<Map<String, Object>> login(@RequestParam String loginName,
                                             @RequestParam String password,
                                             HttpServletResponse response) {
        Map<String, Object> map = userService.login(loginName, password);
        // 刷新令牌写入 httpOnly Cookie（防 XSS）；访问令牌也写 Cookie 供同源 SSE 使用
        CookieUtils.addTokenCookie(response, TokenResolver.REFRESH_COOKIE,
                (String) map.get("refreshToken"), (int) tokenService.getRefreshExpire(), true, "Lax");
        CookieUtils.addTokenCookie(response, TokenResolver.ACCESS_COOKIE,
                (String) map.get("accessToken"), (int) jwtUtil.getAccessExpire(), true, "Lax");
        return Result.success(map);
    }

    @PostMapping("/logout")
    public Result<Void> logout(@RequestAttribute("userId") Long userId,
                              HttpServletRequest request,
                              HttpServletResponse response,
                              @RequestParam(required = false) String refreshToken) {
        String accessToken = TokenResolver.resolveAccessToken(request);
        userService.logout(userId, accessToken, refreshToken);
        CookieUtils.clearTokenCookie(response, TokenResolver.ACCESS_COOKIE);
        CookieUtils.clearTokenCookie(response, TokenResolver.REFRESH_COOKIE);
        return Result.success();
    }

    @GetMapping("/info")
    public Result<UserVO> info(@RequestAttribute("userId") Long userId) {
        return Result.success(userService.getInfo(userId));
    }

    @PostMapping("/updateInfo")
    public Result<Void> updateInfo(@RequestAttribute("userId") Long userId,
                                   @RequestParam String nickName,
                                   @RequestParam(required = false) String introduceSign) {
        userService.updateInfo(userId, nickName, introduceSign);
        return Result.success();
    }

    /** 改密，成功后该用户已签发的令牌全部失效 */
    @PostMapping("/updatePassword")
    public Result<Void> updatePassword(@RequestAttribute("userId") Long userId,
                                       @RequestParam String oldPassword,
                                       @RequestParam String newPassword) {
        userService.updatePassword(userId, oldPassword, newPassword);
        return Result.success();
    }
}
