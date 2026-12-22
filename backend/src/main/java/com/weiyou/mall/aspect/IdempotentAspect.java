package com.weiyou.mall.aspect;

import com.weiyou.mall.annotation.Idempotent;
import com.weiyou.mall.module.infra.service.IdempotentService;
import jakarta.servlet.http.HttpServletRequest;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * 幂等切面，从请求头取出 token 后交给 IdempotentService 消费。
 *
 * 令牌消费逻辑放在 Service 里便于单测，切面只处理 Web 层取值。
 * 优先级为 2，与 @RateLimit 同时使用时在内层执行。
 */
@Aspect
@Component
@Order(2)
public class IdempotentAspect {

    private static final Logger log = LoggerFactory.getLogger(IdempotentAspect.class);

    @Autowired
    private IdempotentService idempotentService;

    /** 消费令牌后执行目标方法，业务失败时归还令牌 */
    @Around("@annotation(idempotent)")
    public Object around(ProceedingJoinPoint pjp, Idempotent idempotent) throws Throwable {
        String token = resolveToken(idempotent.header());
        idempotentService.checkAndConsume(token, idempotent.message());
        try {
            return pjp.proceed();
        } catch (Throwable t) {
            // 业务失败要归还令牌，否则用户重试会被判重复提交
            idempotentService.restore(token);
            throw t;
        }
    }

    private String resolveToken(String headerName) {
        try {
            ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attrs == null) {
                return null;
            }
            HttpServletRequest request = attrs.getRequest();
            return request.getHeader(headerName);
        } catch (Exception e) {
            log.warn("[idempotent] cannot resolve request, treat as no token");
            return null;
        }
    }
}
