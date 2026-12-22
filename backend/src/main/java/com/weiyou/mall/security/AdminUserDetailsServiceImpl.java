package com.weiyou.mall.security;

import com.weiyou.mall.entity.AdminUser;
import com.weiyou.mall.module.user.mapper.AdminUserMapper;
import com.weiyou.mall.module.infra.mapper.RbacMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 管理员 UserDetailsService，按登录名加载管理员及其角色、权限。
 */
@Service
public class AdminUserDetailsServiceImpl implements UserDetailsService {

    @Autowired
    private AdminUserMapper adminUserMapper;
    @Autowired
    private RbacMapper rbacMapper;

    @Override
    public UserDetails loadUserByUsername(String loginUserName) {
        AdminUser admin = adminUserMapper.selectByLoginName(loginUserName);
        if (admin == null) {
            throw new UsernameNotFoundException("管理员不存在: " + loginUserName);
        }
        List<String> roleKeys = rbacMapper.selectRoleKeysByAdmin(admin.getAdminUserId());
        List<String> permKeys = rbacMapper.selectPermKeysByAdmin(admin.getAdminUserId());
        return new AdminUserDetails(admin, roleKeys, permKeys);
    }
}
