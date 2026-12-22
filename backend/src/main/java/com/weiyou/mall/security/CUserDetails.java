package com.weiyou.mall.security;

import com.weiyou.mall.entity.User;
import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

/**
 * C 端登录主体，实现 Spring Security 的 UserDetails。
 *
 * 角色固定为 ROLE_USER，C 端不做细粒度权限。
 */
@Getter
public class CUserDetails implements UserDetails {

    private final Long userId;
    private final String loginName;
    private final String nickName;
    private final String passwordMd5;
    private final boolean locked;
    private final List<String> roleKeys = List.of("USER");
    private final Collection<? extends GrantedAuthority> authorities;

    public CUserDetails(User user) {
        this.userId = user.getUserId();
        this.loginName = user.getLoginName();
        this.nickName = user.getNickName();
        this.passwordMd5 = user.getPasswordMd5();
        this.locked = user.getLocked() != null && user.getLocked() == 1;
        this.authorities = List.of(new SimpleGrantedAuthority("ROLE_USER"));
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public String getPassword() {
        return passwordMd5;
    }

    @Override
    public String getUsername() {
        return loginName;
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
        return !locked;
    }
}
