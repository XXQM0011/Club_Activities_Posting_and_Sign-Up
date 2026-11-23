package com.club.platform.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 活动详情视图
 */
@Data
public class ActivityDetailVO extends ActivityVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String content;

    private Long auditUserId;

    private String auditUserName;

    private LocalDateTime auditTime;

    private String auditRemark;

    private LocalDateTime updateTime;
}
