package com.club.platform.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 报名记录视图
 */
@Data
public class SignupVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long activityId;

    private String activityTitle;

    private String activityCover;

    private String activityLocation;

    private LocalDateTime activityStartTime;

    private LocalDateTime activityEndTime;

    private Integer activityStatus;

    private String activityStatusText;

    private Long userId;

    private String realName;

    private String username;

    private String studentNo;

    private String college;

    private String major;

    private String className;

    private String phone;

    private Integer status;

    private String statusText;

    private Integer waitlistNo;

    private Integer checkinStatus;

    /** 我的签到时间（已签到才有值） */
    private LocalDateTime checkinTime;

    /** 活动当前签到方式 1无条件 2签到码 3二维码（null 表示负责人未发起签到） */
    private Integer checkinMode;

    /** 签到方式中文名 */
    private String checkinModeText;

    /** 签到进行状态：未发起 / 未开始 / 进行中 / 已结束 */
    private String checkinWindowStatus;

    private LocalDateTime signupTime;

    private LocalDateTime auditTime;

    private LocalDateTime cancelTime;

    private String remark;

    /** 是否可取消 */
    private Boolean canCancel;

    /** 是否可签到 */
    private Boolean canCheckin;

    /** 是否可评价 */
    private Boolean canComment;

    /** 是否已评价 */
    private Boolean commented;
}
