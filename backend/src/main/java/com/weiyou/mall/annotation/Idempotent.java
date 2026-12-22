package com.weiyou.mall.annotation;
import com.weiyou.mall.module.infra.controller.IdempotentController;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 接口幂等注解，用于防止重复提交。
 *
 * 令牌由 IdempotentController 签发，提交时通过请求头携带；Redis 不可用时降级放行。
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface Idempotent {

    /** 幂等令牌所在的请求头名称 */
    String header() default "Idempotent-Token";

    /** 令牌有效期，单位秒 */
    int expire() default 300;

    /** 重复提交时的提示语 */
    String message() default "请勿重复提交";
}
