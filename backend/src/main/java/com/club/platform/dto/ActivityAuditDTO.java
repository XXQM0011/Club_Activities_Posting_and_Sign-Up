package com.club.platform.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 活动审核请求
 */
@Data
public class ActivityAuditDTO {

    /**
     * 审核结果：1 通过（进入报名中）、2 驳回（可修改后重新提交）、3 审核不通过（终态，不可重新提交）
     */
    @NotNull(message = "请选择审核结果")
    @Min(value = 1, message = "审核结果取值有误")
    @Max(value = 3, message = "审核结果取值有误")
    private Integer result;

    /** 审核意见（驳回、审核不通过时必填，最多 255 字） */
    @Size(max = 255, message = "审核意见不能超过 255 字")
    private String remark;
}
