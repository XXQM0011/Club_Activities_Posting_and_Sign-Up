package com.club.platform.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 发起签到会话请求（负责人）
 */
@Data
public class CheckinStartDTO {

    /** 签到方式 1无条件 2签到码 3二维码 */
    @NotNull(message = "请选择签到方式")
    @Min(value = 1, message = "签到方式不合法")
    @Max(value = 3, message = "签到方式不合法")
    private Integer mode;

    /** 签到持续时长（分钟），与 code 二选一：给了 duration 则由后端算结束时间 */
    @Min(value = 1, message = "签到时长至少 1 分钟")
    @Max(value = 10080, message = "签到时长最多 7 天")
    private Integer durationMinutes;

    /** 自定义签到码（仅 mode=2 时生效；不填则由后端生成） */
    private String code;
}
