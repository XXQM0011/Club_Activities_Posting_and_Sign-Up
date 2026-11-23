package com.club.platform.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 签到记录视图
 */
@Data
public class CheckinVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long activityId;

    private String activityTitle;

    private Long userId;

    private String realName;

    private String studentNo;

    private LocalDateTime checkinTime;

    /** 方式 1二维码 2人工补签 3无条件 4签到码 */
    private Integer checkinType;

    /** 方式中文名 */
    private String checkinTypeText;

    private Integer status;

    private String remark;
}
