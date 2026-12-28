package com.mall.api.security;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 标记需要登录（任意已登录用户）才能访问的接口，主要用于 OpenAPI 文档标注。
 * 拦截器默认要求 /api/** 下除白名单外均需登录，因此不标注也会被拦截。
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface RequireLogin {
}
