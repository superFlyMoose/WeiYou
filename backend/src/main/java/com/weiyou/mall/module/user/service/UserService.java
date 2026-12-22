package com.weiyou.mall.module.user.service;
import com.weiyou.mall.module.infra.service.TokenService;

import com.weiyou.mall.common.BizException;
import com.weiyou.mall.common.ResultCode;
import com.weiyou.mall.entity.User;
import com.weiyou.mall.module.user.mapper.UserMapper;
import com.weiyou.mall.security.CUserDetails;
import com.weiyou.mall.security.CUserDetailsServiceImpl;
import com.weiyou.mall.vo.UserVO;
import com.weiyou.mall.util.JwtUtil;
import com.weiyou.mall.util.MD5Util;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * C 端用户服务：注册、登录、资料修改和改密。
 */
@Service
public class UserService {

    @Autowired
    private UserMapper userMapper;
    @Autowired
    private JwtUtil jwtUtil;
    @Autowired
    private TokenService tokenService;
    @Autowired
    private CUserDetailsServiceImpl cUserDetailsService;
    @Autowired
    private PasswordEncoder passwordEncoder;

    public void register(String loginName, String password, String nickName) {
        if (userMapper.selectByLoginName(loginName) != null) {
            throw new BizException(ResultCode.USER_EXIST);
        }
        User user = new User();
        user.setLoginName(loginName);
        user.setNickName(nickName == null || nickName.isEmpty() ? loginName : nickName);
        user.setPasswordMd5(passwordEncoder.encode(password));
        user.setIntroduceSign("");
        userMapper.insert(user);
    }

    /**
     * 登录：经 CUserDetailsService 载入用户身份，校验密码后签发访问令牌和刷新令牌。
     */
    public Map<String, Object> login(String loginName, String password) {
        CUserDetails details = cUserDetailsService.loadByLoginName(loginName);
        if (!details.isAccountNonLocked() || !details.isEnabled()) {
            throw new BizException(ResultCode.USER_DISABLED);
        }
        String stored = details.getPassword();
        // 老数据是未加盐 MD5，首次登录校验通过后换成 BCrypt 存回去
        if (MD5Util.isLegacyMd5(stored)) {
            if (!stored.equals(MD5Util.md5(password))) {
                throw new BizException(ResultCode.LOGIN_FAIL);
            }
            User u = userMapper.selectById(details.getUserId());
            if (u != null) {
                u.setPasswordMd5(passwordEncoder.encode(password));
                userMapper.updateById(u);
            }
        } else if (!passwordEncoder.matches(password, stored)) {
            throw new BizException(ResultCode.LOGIN_FAIL);
        }
        Long userId = details.getUserId();
        List<String> roles = details.getRoleKeys();

        String accessToken = jwtUtil.createAccessToken("user", userId, roles, List.of(),
                tokenService.getTokenVersion("user", userId));
        String refreshToken = tokenService.createRefreshToken("user", userId, roles, List.of());

        Map<String, Object> map = new HashMap<>();
        map.put("accessToken", accessToken);
        map.put("refreshToken", refreshToken);
        map.put("tokenType", "Bearer");
        map.put("expiresIn", jwtUtil.getAccessExpire());
        map.put("userId", userId);
        map.put("nickName", details.getNickName());
        return map;
    }

    /**
     * 登出，令牌吊销统一走 TokenService。
     */
    public void logout(Long userId, String accessToken, String refreshToken) {
        tokenService.logout(accessToken, "user", userId, refreshToken);
    }

    /**
     * 查询用户信息，返回 {@link UserVO} 而不是实体，避免密码哈希等内部字段带到前端。
     */
    public UserVO getInfo(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            return null;
        }
        UserVO vo = new UserVO();
        vo.setUserId(user.getUserId());
        vo.setNickName(user.getNickName());
        vo.setLoginName(user.getLoginName());
        vo.setIntroduceSign(user.getIntroduceSign());
        vo.setCreateTime(user.getCreateTime());
        return vo;
    }

    public void updateInfo(Long userId, String nickName, String introduceSign) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(ResultCode.LOGIN_FAIL);
        }
        user.setNickName(nickName);
        user.setIntroduceSign(introduceSign);
        userMapper.updateById(user);
    }

    public void updatePassword(Long userId, String oldPassword, String newPassword) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(ResultCode.LOGIN_FAIL);
        }
        if (MD5Util.isLegacyMd5(user.getPasswordMd5())) {
            if (!user.getPasswordMd5().equals(MD5Util.md5(oldPassword))) {
                throw new BizException(ResultCode.PARAM_ERROR, "原密码错误");
            }
        } else if (!passwordEncoder.matches(oldPassword, user.getPasswordMd5())) {
            throw new BizException(ResultCode.PARAM_ERROR, "原密码错误");
        }
        user.setPasswordMd5(passwordEncoder.encode(newPassword));
        userMapper.updateById(user);
        // 改密后旧令牌全部作废：版本号自增让访问令牌失效，刷新令牌按用户吊销
        tokenService.bumpTokenVersion("user", userId);
        tokenService.revokeByUser("user", userId);
    }
}
