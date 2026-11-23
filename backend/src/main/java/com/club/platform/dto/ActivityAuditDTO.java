package com.club.platform.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 活动审核请求
 */
@Data
public class ActivityAuditDTO {

    /** 1通过 2驳回 */
    @NotNull(message = "请选择审核结果")
    @Min(value = 1, message = "审核结果取值有误")
    @Max(value = 2, message = "审核结果取值有误")
    private Integer result;

    /** 审核意见（驳回时必填） */
    private String remark;
}
