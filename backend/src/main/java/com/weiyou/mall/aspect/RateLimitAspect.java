package com.weiyou.mall.aspect;

import com.weiyou.mall.annotation.RateLimit;
import com.weiyou.mall.module.infra.service.RateLimiterService;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.annotation.Order;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;

/**
 * 限流切面，解析注解拼出 key 后交给 RateLimiterService 计数。
 *
 * 限流算法和降级在 Service 里，切面只负责取注解、算 key。
 * 优先级为 1，与 @Idempotent 同时使用时在外层先执行。
 */
@Aspect
@Component
@Order(1)
public class RateLimitAspect {

    private static final Logger log = LoggerFactory.getLogger(RateLimitAspect.class);

    @Autowired
    private RateLimiterService rateLimiterService;

    /** 先占用限流配额，再执行目标方法 */
    @Around("@annotation(rateLimit)")
    public Object around(ProceedingJoinPoint pjp, RateLimit rateLimit) throws Throwable {
        String key = buildKey(pjp, rateLimit);
        rateLimiterService.tryAcquire(key, rateLimit.limit(), rateLimit.window(), rateLimit.message());
        return pjp.proceed();
    }

    private String buildKey(ProceedingJoinPoint pjp, RateLimit rateLimit) {
        String base = rateLimit.key();
        if (base == null || base.isEmpty()) {
            MethodSignature ms = (MethodSignature) pjp.getSignature();
            Method method = ms.getMethod();
            base = method.getDeclaringClass().getName() + "#" + method.getName();
        }
        if (rateLimit.perUser()) {
            base = base + ":u:" + currentUser();
        }
        return base;
    }

    private String currentUser() {
        try {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getName())) {
                return auth.getName();
            }
        } catch (Exception ignored) {
        }
        return "anonymous";
    }
}
