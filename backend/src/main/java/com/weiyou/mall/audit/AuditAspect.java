package com.weiyou.mall.audit;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * 审计切面，拦截 {@link Audit} 标记的方法并记录调用参数和异常结果。
 */
@Aspect
@Component
@Order(10)
public class AuditAspect {

    private final AuditService auditService;

    public AuditAspect(AuditService auditService) {
        this.auditService = auditService;
    }

    /** 执行目标方法，无论成功或失败都写入审计记录 */
    @Around("@annotation(audit)")
    public Object around(ProceedingJoinPoint joinPoint, Audit audit) throws Throwable {
        Throwable failure = null;
        try {
            return joinPoint.proceed();
        } catch (Throwable error) {
            failure = error;
            throw error;
        } finally {
            auditService.record(audit, joinPoint.getArgs(), failure);
        }
    }
}
