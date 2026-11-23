package com.club.platform.security.annotation;

import java.lang.annotation.*;

/**
 * 标记该接口无需登录即可访问
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface Anonymous {
}
