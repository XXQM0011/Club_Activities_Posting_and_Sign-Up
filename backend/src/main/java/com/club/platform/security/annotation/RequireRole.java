package com.club.platform.security.annotation;

import com.club.platform.constant.RoleCode;

import java.lang.annotation.*;

/**
 * 角色校验注解，标注在 Controller 类或方法上
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RequireRole {

    /** 允许访问的角色编码，满足其一即可 */
    String[] value() default {RoleCode.ADMIN};

    /** 多个角色是否必须全部具备（默认否） */
    boolean requireAll() default false;
}
