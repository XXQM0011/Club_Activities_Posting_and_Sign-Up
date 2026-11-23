package com.club.platform.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 报名审核请求（负责人审核某条报名）
 */
@Data
public class SignupAuditDTO {

    @NotNull(message = "请选择审核结果")
    @Min(value = 1, message = "审核结果取值有误")
    @Max(value = 2, message = "审核结果取值有误")
    private Integer result;

    private String remark;
}
