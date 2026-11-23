package com.club.platform.security.annotation;

import java.lang.annotation.*;

/**
 * 操作日志注解：标注在 Controller 方法上，由 {@code OperationLogAspect} 记录
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface OperationLog {

    /** 所属模块，如"活动管理" */
    String module() default "";

    /** 操作描述，如"审核活动" */
    String value() default "";

    /** 是否记录请求参数 */
    boolean saveParams() default true;
}
