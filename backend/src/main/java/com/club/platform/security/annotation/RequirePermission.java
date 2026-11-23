package com.club.platform.security.annotation;

import java.lang.annotation.*;

/**
 * 权限点校验注解，标注在 Controller 方法上
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RequirePermission {

    /** 权限编码，如 activity:audit */
    String[] value();
}
