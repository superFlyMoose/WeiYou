package com.weiyou.mall.security;

import com.weiyou.mall.entity.AdminUser;
import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * B 端登录主体，实现 Spring Security 的 UserDetails。
 *
 * 权限集合由角色（加 ROLE_ 前缀）和权限标识（原值）拼成。
 */
@Getter
public class AdminUserDetails implements UserDetails {

    private final Long adminUserId;
    private final String loginUserName;
    private final String loginPassword;
    private final String nickName;
    /** 账号是否被锁定，对应 admin_user.locked = 1 */
    private final boolean locked;
    private final List<String> roleKeys;
    private final List<String> permKeys;
    private final Collection<? extends GrantedAuthority> authorities;

    public AdminUserDetails(AdminUser admin, List<String> roleKeys, List<String> permKeys) {
        this.adminUserId = admin.getAdminUserId();
        this.loginUserName = admin.getLoginUserName();
        this.loginPassword = admin.getLoginPassword();
        this.nickName = admin.getNickName();
        this.locked = admin.getLocked() != null && admin.getLocked() == 1;
        this.roleKeys = roleKeys == null ? List.of() : roleKeys;
        this.permKeys = permKeys == null ? List.of() : permKeys;

        List<GrantedAuthority> auths = new ArrayList<>();
        for (String rk : this.roleKeys) {
            auths.add(new SimpleGrantedAuthority("ROLE_" + rk));
        }
        for (String pk : this.permKeys) {
            auths.add(new SimpleGrantedAuthority(pk));
        }
        this.authorities = auths;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public String getPassword() {
        return loginPassword;
    }

    @Override
    public String getUsername() {
        return loginUserName;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return !locked;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return true;
    }
}
