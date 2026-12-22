package com.weiyou.mall.module.user.service;
import com.weiyou.mall.module.infra.service.TokenService;

import com.weiyou.mall.common.BizException;
import com.weiyou.mall.common.ResultCode;
import com.weiyou.mall.security.AdminUserDetails;
import com.weiyou.mall.security.AdminUserDetailsServiceImpl;
import com.weiyou.mall.entity.AdminUser;
import com.weiyou.mall.module.user.mapper.AdminUserMapper;
import com.weiyou.mall.util.JwtUtil;
import com.weiyou.mall.util.MD5Util;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 管理员登录与登出，令牌签发和吊销分别交给 JwtUtil、TokenService。
 */
@Service
public class AdminUserService {

    @Autowired
    private AdminUserDetailsServiceImpl adminUserDetailsService;
    @Autowired
    private AdminUserMapper adminUserMapper;
    @Autowired
    private JwtUtil jwtUtil;
    @Autowired
    private TokenService tokenService;
    @Autowired
    private PasswordEncoder passwordEncoder;

    /**
     * 管理员登录：经 AdminUserDetailsService 载入身份和权限，校验密码后签发访问令牌与刷新令牌。
     */
    public Map<String, Object> login(String loginUserName, String loginPassword) {
        AdminUserDetails details;
        try {
            details = (AdminUserDetails) adminUserDetailsService.loadUserByUsername(loginUserName);
        } catch (UsernameNotFoundException e) {
            throw new BizException(ResultCode.LOGIN_FAIL);
        }
        String stored = details.getPassword();
        // 老数据是未加盐 MD5，首次登录校验通过后换成 BCrypt 存回去
        if (MD5Util.isLegacyMd5(stored)) {
            if (!stored.equals(MD5Util.md5(loginPassword))) {
                throw new BizException(ResultCode.LOGIN_FAIL);
            }
            AdminUser admin = adminUserMapper.selectByLoginName(loginUserName);
            if (admin != null) {
                admin.setLoginPassword(passwordEncoder.encode(loginPassword));
                adminUserMapper.updateById(admin);
            }
        } else if (!passwordEncoder.matches(loginPassword, stored)) {
            throw new BizException(ResultCode.LOGIN_FAIL);
        }
        if (!details.isAccountNonLocked()) {
            throw new BizException(ResultCode.LOGIN_FAIL, "账号已被锁定");
        }

        List<String> roles = details.getRoleKeys();
        List<String> perms = details.getPermKeys();

        String accessToken = jwtUtil.createAccessToken("admin", details.getAdminUserId(), roles, perms,
                tokenService.getTokenVersion("admin", details.getAdminUserId()));
        String refreshToken = tokenService.createRefreshToken("admin", details.getAdminUserId(), roles, perms);

        Map<String, Object> map = new HashMap<>();
        map.put("accessToken", accessToken);
        map.put("refreshToken", refreshToken);
        map.put("tokenType", "Bearer");
        map.put("expiresIn", jwtUtil.getAccessExpire());
        map.put("adminUserId", details.getAdminUserId());
        map.put("nickName", details.getNickName());
        map.put("roles", roles);
        map.put("perms", perms);
        return map;
    }

    /**
     * 登出，令牌吊销统一走 TokenService。
     */
    public void logout(Long adminId, String accessToken, String refreshToken) {
        tokenService.logout(accessToken, "admin", adminId, refreshToken);
    }
}
