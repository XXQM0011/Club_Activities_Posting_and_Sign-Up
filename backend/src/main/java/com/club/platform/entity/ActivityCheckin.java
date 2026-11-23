package com.club.platform.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 活动签到实体
 */
@Data
@TableName("activity_checkin")
public class ActivityCheckin implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long activityId;

    private Long signupId;

    private Long userId;

    private LocalDateTime checkinTime;

    /** 方式 1二维码 2人工补签 3无条件 4签到码 */
    private Integer checkinType;

    /** 1正常 2异常 */
    private Integer status;

    private String ip;

    private String remark;
}
