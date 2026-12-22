package com.weiyou.mall.config;
import com.weiyou.mall.module.user.service.AdminUserService;
import com.weiyou.mall.module.user.service.UserService;

import com.weiyou.mall.common.BizException;
import com.weiyou.mall.common.Result;
import com.weiyou.mall.common.ResultCode;
import com.weiyou.mall.security.JwtAuthException;
import com.weiyou.mall.security.JwtAuthenticationFilter;
import com.weiyou.mall.security.LoginPrincipal;
import com.weiyou.mall.module.infra.service.TokenService;
import com.weiyou.mall.util.JwtUtil;
import com.weiyou.mall.module.user.mapper.UserMapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.io.IOException;
import java.util.Arrays;

/**
 * Spring Security 配置，全站无状态，身份由 JWT 承载。
 *
 * 认证失败返回 JSON 401（令牌过期 4011，非法 4012），授权失败返回 JSON 403；
 * CORS 交给 Security 统一处理，保证 401/403 响应也带 CORS 头。
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    // SSE 的 Flux 在 Reactor 线程上执行，默认 MODE_THREADLOCAL 会让 SecurityContext 丢失，
    // 工具调用取不到登录身份会抛 UNAUTHORIZED，改成 MODE_INHERITABLETHREADLOCAL 让子线程继承
    static {
        SecurityContextHolder.setStrategyName(SecurityContextHolder.MODE_INHERITABLETHREADLOCAL);
    }

    @Autowired
    private JwtUtil jwtUtil;
    @Autowired
    private TokenService tokenService;
    @Autowired
    private UserMapper userMapper;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   CorsConfigurationSource corsConfigurationSource) throws Exception {
        http
            // 前后端分离 REST，关闭 CSRF
            .csrf(AbstractHttpConfigurer::disable)
            // 统一 CORS（Security 的 CorsFilter 优先处理，保证 401/403 也带 CORS 头）
            .cors(cors -> cors.configurationSource(corsConfigurationSource))
            .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                // 预检放行
                .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                // 登录 / 刷新令牌 公开
                .requestMatchers("/api/c/user/register", "/api/c/user/login",
                        "/api/b/admin/login", "/api/auth/refresh").permitAll()
                // C 端公开浏览
                .requestMatchers("/api/c/goods/**", "/api/c/index/**",
                        "/api/c/seckill/activities/**").permitAll()
                // 接口文档公开：swagger-ui 页面、规范、静态资源
                .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**",
                        "/webjars/**").permitAll()
                .requestMatchers("/error").permitAll()
                // B 端后台要求令牌里 type=admin，否则 C 端用户登录后就能调后台接口改商品、发货、看用户
                // /api/b/admin/login 已在上面放行，规则按顺序匹配不受影响
                .requestMatchers("/api/b/**").access((authentication, context) ->
                        new AuthorizationDecision(isAdminPrincipal(authentication.get())))
                // 其余 /api 均需登录
                .requestMatchers("/api/**").authenticated()
                // 非 /api 路径放行（静态资源、健康检查等）
                .anyRequest().permitAll()
            )
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint((req, res, e) -> {
                    // 区分令牌过期(4011)与伪造/失效(4012)；其余（缺令牌）返回通用 401
                    ResultCode rc = (e instanceof JwtAuthException)
                            ? ((JwtAuthException) e).getResultCode()
                            : ResultCode.UNAUTHORIZED;
                    writeJson(res, HttpServletResponse.SC_UNAUTHORIZED, rc.getCode(), rc.getMsg());
                })
                .accessDeniedHandler((req, res, e) ->
                        writeJson(res, HttpServletResponse.SC_FORBIDDEN,
                                ResultCode.PERMISSION_DENIED.getCode(), ResultCode.PERMISSION_DENIED.getMsg()))
            )
            // JWT 过滤器在用户名密码过滤器之前
            .addFilterBefore(new JwtAuthenticationFilter(jwtUtil, tokenService, userMapper),
                    UsernamePasswordAuthenticationFilter.class)
            .httpBasic(AbstractHttpConfigurer::disable)
            .formLogin(AbstractHttpConfigurer::disable);

        return http.build();
    }

    /**
     * 判断当前登录主体是否为管理员，只看令牌里的 type=admin。
     *
     * 角色 ROLE_xxx 在 C 端用户身上也可能有，按角色判会误放行。
     */
    private boolean isAdminPrincipal(Authentication authentication) {
        if (authentication == null) {
            return false;
        }
        Object principal = authentication.getPrincipal();
        return principal instanceof LoginPrincipal lp && "admin".equals(lp.getType());
    }

    private void writeJson(HttpServletResponse res, int httpStatus, int code, String msg) throws IOException {
        res.setStatus(httpStatus);
        res.setContentType("application/json;charset=UTF-8");
        res.setCharacterEncoding("UTF-8");
        String body = "{\"code\":" + code + ",\"msg\":\"" + msg + "\",\"data\":null}";
        res.getWriter().write(body);
    }

    /**
     * 新密码使用 BCrypt；历史 MD5 在首次登录校验成功后自动升级为 BCrypt。
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * CORS 配置源。默认只允许本地前端，生产必须显式配置域名白名单。
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource(
            @Value("${weiyou.cors.allowed-origins:http://localhost:5173,http://localhost:28020}")
            String allowedOrigins) {
        CorsConfiguration configuration = new CorsConfiguration();
        if ("*".equals(allowedOrigins.trim())) {
            throw new IllegalStateException(
                    "weiyou.cors.allowed-origins 不允许使用 *，请配置明确的域名白名单");
        }
        Arrays.stream(allowedOrigins.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .forEach(configuration::addAllowedOrigin);
        configuration.addAllowedHeader("*");
        configuration.addAllowedMethod("*");
        configuration.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
