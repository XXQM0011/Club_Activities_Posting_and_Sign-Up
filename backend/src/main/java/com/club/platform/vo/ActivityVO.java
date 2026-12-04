package com.club.platform.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 活动列表视图
 */
@Data
public class ActivityVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private String title;

    private String cover;

    private Long categoryId;

    private String categoryName;

    private Long clubId;

    private String clubName;

    private Long leaderId;

    private String leaderName;

    private String summary;

    private String location;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    private LocalDateTime signupStartTime;

    private LocalDateTime signupEndTime;

    private Integer capacity;

    private Integer enrolledCount;

    private Integer waitlistCount;

    private Integer needAudit;

    private Integer status;

    private String statusText;

    private BigDecimal scoreAvg;

    private Integer commentCount;

    private Integer viewCount;

    private LocalDateTime createTime;

    /** 剩余名额 */
    private Integer remainCount;

    /** 当前登录用户的报名状态（null 表示未报名） */
    private Integer mySignupStatus;

    private Long mySignupId;

    private Integer myCheckinStatus;

    /** 我的签到时间（已签到才有值） */
    private LocalDateTime myCheckinTime;

    /** 活动当前签到方式 1无条件 2签到码 3二维码（null 表示负责人未发起签到） */
    private Integer checkinMode;

    /** 签到方式中文名 */
    private String checkinModeText;

    /** 签到进行状态：未发起 / 未开始 / 进行中 / 已结束 */
    private String checkinWindowStatus;

    /** 当前登录用户此刻是否可签到 */
    private Boolean canCheckin;

    /** 是否可报名 */
    private Boolean canSignup;

    /** 审核人 ID（仅驳回/通过后才有值） */
    private Long auditUserId;

    /** 审核人姓名 */
    private String auditUserName;

    /** 审核时间 */
    private LocalDateTime auditTime;

    /** 审核意见（驳回时为驳回原因，负责人据此修改） */
    private String auditRemark;
}
