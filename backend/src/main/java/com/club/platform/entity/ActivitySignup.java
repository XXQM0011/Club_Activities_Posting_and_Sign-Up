package com.club.platform.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 活动报名实体
 */
@Data
@TableName("activity_signup")
public class ActivitySignup implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long activityId;

    private Long userId;

    /** 0待审核 1已通过 2已取消 3候补中 4已拒绝 */
    private Integer status;

    /** 候补序号，0 表示非候补 */
    private Integer waitlistNo;

    /** 签到状态 0未签到 1已签到 */
    private Integer checkinStatus;

    private String remark;

    private LocalDateTime signupTime;

    private LocalDateTime auditTime;

    private LocalDateTime cancelTime;

    @TableLogic
    @TableField(select = false)
    private Integer deleted;
}
