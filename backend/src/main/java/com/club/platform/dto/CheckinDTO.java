package com.club.platform.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 学生签到请求
 * <p>无条件签到只需传 activityId；签到码/二维码签到必须带 code。</p>
 */
@Data
public class CheckinDTO {

    /** 活动ID（无条件签到必传；带 code 时可不传，后端按码反查活动） */
    private Long activityId;

    /** 签到码 / 二维码内容中的 code 字段（无条件签到可不传） */
    private String code;
}
