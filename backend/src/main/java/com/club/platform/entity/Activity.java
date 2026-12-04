package com.club.platform.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 活动实体
 */
@Data
@TableName("activity")
public class Activity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private String title;

    private String cover;

    private Long categoryId;

    private Long clubId;

    private Long leaderId;

    private String summary;

    private String content;

    private String location;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    private LocalDateTime signupStartTime;

    private LocalDateTime signupEndTime;

    private Integer capacity;

    /** 已通过报名人数（冗余计数，原子更新） */
    private Integer enrolledCount;

    /** 候补人数 */
    private Integer waitlistCount;

    /** 报名是否需要审核 */
    private Integer needAudit;

    private String checkinCode;

    /** 签到方式 1无条件 2签到码 3二维码（null 表示尚未发起签到） */
    private Integer checkinMode;

    /** 本次签到开始时间 */
    private LocalDateTime checkinStartTime;

    /** 本次签到结束时间 */
    private LocalDateTime checkinEndTime;

    /** 0草稿 1待审核 2已驳回 3报名中 4进行中 5已结束 6已取消 7审核不通过 */
    private Integer status;

    private Long auditUserId;

    private LocalDateTime auditTime;

    private String auditRemark;

    private BigDecimal scoreAvg;

    private Integer commentCount;

    private Integer viewCount;

    @TableLogic
    @TableField(select = false)
    private Integer deleted;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
