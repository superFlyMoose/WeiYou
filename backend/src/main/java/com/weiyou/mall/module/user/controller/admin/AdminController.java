package com.weiyou.mall.module.user.controller.admin;

import com.weiyou.mall.common.Result;
import com.weiyou.mall.entity.Goods;
import com.weiyou.mall.entity.Order;
import com.weiyou.mall.entity.User;
import com.weiyou.mall.security.LoginPrincipal;
import com.weiyou.mall.module.goods.mapper.GoodsMapper;
import com.weiyou.mall.module.order.mapper.OrderMapper;
import com.weiyou.mall.module.user.service.AdminUserService;
import com.weiyou.mall.module.infra.service.TokenService;
import com.weiyou.mall.module.user.mapper.UserMapper;
import com.weiyou.mall.util.CookieUtils;
import com.weiyou.mall.util.JwtUtil;
import com.weiyou.mall.util.TokenResolver;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.access.prepost.PreAuthorize;

import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * 运营后台管理员接口：登录、登出、当前身份和首页统计。
 */
@RestController
@RequestMapping("/api/b/admin")
public class AdminController {

    @Autowired
    private AdminUserService adminUserService;
    @Autowired
    private JwtUtil jwtUtil;
    @Autowired
    private TokenService tokenService;
    @Autowired
    private UserMapper userMapper;
    @Autowired
    private GoodsMapper goodsMapper;
    @Autowired
    private OrderMapper orderMapper;

    @PostMapping("/login")
    public Result<Object> login(@RequestParam String loginUserName,
                                @RequestParam String loginPassword,
                                HttpServletResponse response) {
        Map<String, Object> map = adminUserService.login(loginUserName, loginPassword);
        // 刷新令牌写入 httpOnly Cookie（防 XSS）；访问令牌也写 Cookie 供同源 SSE 使用
        CookieUtils.addTokenCookie(response, TokenResolver.REFRESH_COOKIE,
                (String) map.get("refreshToken"), (int) tokenService.getRefreshExpire(), true, "Lax");
        CookieUtils.addTokenCookie(response, TokenResolver.ACCESS_COOKIE,
                (String) map.get("accessToken"), (int) jwtUtil.getAccessExpire(), true, "Lax");
        return Result.success(map);
    }

    @PostMapping("/logout")
    public Result<Void> logout(@RequestAttribute("adminId") Long adminId,
                               HttpServletRequest request,
                               HttpServletResponse response,
                               @RequestParam(required = false) String refreshToken) {
        String accessToken = TokenResolver.resolveAccessToken(request);
        adminUserService.logout(adminId, accessToken, refreshToken);
        CookieUtils.clearTokenCookie(response, TokenResolver.ACCESS_COOKIE);
        CookieUtils.clearTokenCookie(response, TokenResolver.REFRESH_COOKIE);
        return Result.success();
    }

    /** 当前登录管理员的身份和权限，前端用来控制菜单 */
    @GetMapping("/rbac/me")
    public Result<Map<String, Object>> rbacMe() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        LoginPrincipal principal = (LoginPrincipal) auth.getPrincipal();
        Map<String, Object> map = new HashMap<>();
        map.put("type", principal.getType());
        map.put("id", principal.getId());
        map.put("roles", principal.getRoles());
        map.put("perms", principal.getPerms());
        return Result.success(map);
    }

    /** 首页统计：用户数、商品数、订单数和今日订单数 */
    @GetMapping("/dashboard")
    @PreAuthorize("hasAuthority('PERM_DASHBOARD')")
    public Result<Map<String, Object>> dashboard() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("userCount", userMapper.selectCount(null));
        stats.put("goodsCount", goodsMapper.selectCount(null));
        stats.put("orderCount", orderMapper.selectCount(null));
        // 今日订单从零点开始算
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        Date todayStart = cal.getTime();
        long todayOrderCount = orderMapper.selectCount(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<Order>()
                        .ge(Order::getCreateTime, todayStart));
        stats.put("todayOrderCount", todayOrderCount);
        return Result.success(stats);
    }
}
