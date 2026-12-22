package com.weiyou.mall.security;

import com.weiyou.mall.common.ResultCode;
import com.weiyou.mall.module.infra.service.TokenService;
import com.weiyou.mall.util.JwtUtil;
import com.weiyou.mall.util.TokenResolver;
import com.weiyou.mall.entity.User;
import com.weiyou.mall.module.user.mapper.UserMapper;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.UnsupportedJwtException;
import io.jsonwebtoken.security.SignatureException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * JWT 认证过滤器，解析访问令牌后写入 SecurityContext。
 *
 * 令牌依次从 Authorization: Bearer、token 请求头、查询参数、access_token Cookie 取，
 * 见 TokenResolver。黑名单命中或 tv 版本不匹配抛 4012；过期和其他解析失败不设认证，交给后续流程。
 * 由 SecurityConfig 用 new 创建，避免被扫描成独立 Servlet Filter。
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(JwtAuthenticationFilter.class);

    private final JwtUtil jwtUtil;
    private final TokenService tokenService;
    private final UserMapper userMapper;

    public JwtAuthenticationFilter(JwtUtil jwtUtil, TokenService tokenService, UserMapper userMapper) {
        this.jwtUtil = jwtUtil;
        this.tokenService = tokenService;
        this.userMapper = userMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String token = TokenResolver.resolveAccessToken(request);
        if (StringUtils.hasText(token)) {
            try {
                Claims claims = jwtUtil.parseToken(token);
                String type = claims.get("type", String.class);
                Long id = claims.get("id", Long.class);
                if ("user".equals(type)) {
                    User user = userMapper.selectById(id);
                    if (user == null || (user.getLocked() != null && user.getLocked() == 1)) {
                        throw new JwtAuthException(ResultCode.USER_DISABLED, "账号已被禁用，请重新登录");
                    }
                }
                // 同一次解析复用 claims，避免同一令牌重复验签
                List<String> roles = claims.get("roles", List.class);
                List<String> perms = claims.get("perms", List.class);
                if (roles == null) {
                    roles = List.of();
                }
                if (perms == null) {
                    perms = List.of();
                }

                // 黑名单校验：已退出或吊销的令牌立即失效。
                // Redis 不可用时放行：JWT 验签已经过了，不能因为缓存层故障让整站 401/500。
                // 代价是故障期间已吊销的令牌仍可用，属可用性优先的取舍。
                String jti = claims.get("jti", String.class);
                try {
                    if (tokenService.isBlacklisted(jti)) {
                        throw new JwtAuthException(ResultCode.JWT_INVALID, "令牌已失效，请重新登录");
                    }
                } catch (JwtAuthException e) {
                    throw e;
                } catch (Exception e) {
                    log.warn("[auth] redis unavailable, skip blacklist check, jti={}", jti, e);
                }

                // 版本校验：改密或强制下线后版本号自增，旧令牌 tv 对不上即失效。Redis 异常时同样放行
                Long tokenTv = claims.get("tv", Long.class);
                if (tokenTv != null) {
                    try {
                        long stored = tokenService.getTokenVersion(type, id);
                        if (tokenTv != stored) {
                            throw new JwtAuthException(ResultCode.JWT_INVALID, "令牌已失效，请重新登录");
                        }
                    } catch (JwtAuthException e) {
                        throw e;
                    } catch (Exception e) {
                        log.warn("[auth] redis unavailable, skip token version check, type={}, id={}", type, id, e);
                    }
                }

                // 角色补 ROLE_ 前缀，权限标识用原值
                List<GrantedAuthority> authorities = new ArrayList<>();
                for (String r : roles) {
                    authorities.add(new SimpleGrantedAuthority("ROLE_" + r));
                }
                for (String p : perms) {
                    authorities.add(new SimpleGrantedAuthority(p));
                }

                LoginPrincipal principal = new LoginPrincipal(type, id, roles, perms);
                UsernamePasswordAuthenticationToken authentication =
                        new UsernamePasswordAuthenticationToken(principal, null, authorities);
                authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                SecurityContextHolder.getContext().setAuthentication(authentication);

                // 兼容旧控制器通过 @RequestAttribute("userId"/"adminId") 取登录身份
                if ("admin".equals(type)) {
                    request.setAttribute("adminId", id);
                } else {
                    request.setAttribute("userId", id);
                }
            } catch (ExpiredJwtException e) {
                // 过期不设认证，前端拿刷新令牌静默续期
            } catch (SignatureException | MalformedJwtException | UnsupportedJwtException e) {
                // 签名错或格式错，视为伪造，不设认证，是否放行由 Security 决定
            } catch (JwtException | IllegalArgumentException e) {
                // 其他解析失败同样忽略，走未认证流程
            }
        }
        filterChain.doFilter(request, response);
    }
}
