package com.iflytek.astron.console.commons.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Rate limit annotation
 * 定义限流策略
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface RateLimit {

    // Default values for annotation
    int DEFAULT_WINDOW = 60;
    int DEFAULT_LIMIT = 10;

    /**
     * Custom limit key; when empty, auto-use className.methodName
     * 支持四种模式：IP(针对访问来源IP)、USER(针对用户ID)、IP_USER(IP+用户ID双重绑定)、IP_USERAGENT(IP+浏览器标识)，默认USER
     */
    String key() default "";

    /**
     * Time window in seconds; default 60
     * 时间窗口
     */
    int window() default DEFAULT_WINDOW;

    /**
     * Max allowed requests per window
     */
    int limit() default DEFAULT_LIMIT;

    /**
     * Limit dimension: IP, USER, IP_USER, IP_USERAGENT
     */
    String dimension() default "USER";
}
