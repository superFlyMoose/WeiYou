package com.weiyou.mall.security;

import com.weiyou.mall.common.BizException;
import com.weiyou.mall.common.ResultCode;
import com.weiyou.mall.entity.User;
import com.weiyou.mall.module.user.mapper.UserMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * C 端用户加载入口，按登录名返回 CUserDetails。
 *
 * 不实现 UserDetailsService，避免和 AdminUserDetailsServiceImpl 出现两个
 * UserDetailsService Bean 导致自动装配冲突，这里用普通方法加载。
 */
@Service
public class CUserDetailsServiceImpl {

    @Autowired
    private UserMapper userMapper;

    public CUserDetails loadByLoginName(String loginName) {
        User user = userMapper.selectByLoginName(loginName);
        if (user == null) {
            throw new BizException(ResultCode.LOGIN_FAIL, "用户不存在");
        }
        return new CUserDetails(user);
    }
}
