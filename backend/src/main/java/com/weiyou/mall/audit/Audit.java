package com.weiyou.mall.audit;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 操作审计注解，标记需要记录审计日志的方法。
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Audit {

    /** 操作动作，如 GOODS_ADD */
    String action();

    /** 操作对象类型，如 GOODS */
    String targetType();
}
