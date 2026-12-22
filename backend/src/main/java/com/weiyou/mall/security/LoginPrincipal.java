package com.weiyou.mall.security;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.security.Principal;
import java.util.List;

/**
 * 放在 SecurityContext 里的登录主体，type 为 user 或 admin，roles/perms 来自 JWT。
 *
 * 实现 Principal 是为了让 Authentication#getName() 稳定返回 type:id，
 * 否则会退化成 toString() 把权限拼进去，按用户限流的 key 会随权限变化而漂移。
 */
@Data
@AllArgsConstructor
public class LoginPrincipal implements Principal {

    private String type;
    private Long id;
    private List<String> roles;
    private List<String> perms;

    @Override
    public String getName() {
        return type + ":" + id;
    }
}
