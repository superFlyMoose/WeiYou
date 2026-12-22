package com.weiyou.mall.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 方法级限流注解，基于 Redis 固定窗口计数。
 *
 * 默认按接口维度计数，perUser 为 true 时按登录主体计数；Redis 不可用时记日志放行。
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RateLimit {

    /** 限流 key，为空时用"类名#方法名" */
    String key() default "";

    /** 窗口内允许的最大请求数 */
    int limit() default 10;

    /** 窗口长度，单位秒 */
    int window() default 1;

    /** 是否按登录用户限流，key 追加登录主体 */
    boolean perUser() default false;

    /** 超限提示语 */
    String message() default "请求过于频繁，请稍后再试";
}
