package com.club.platform.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 站内通知视图
 */
@Data
public class NotificationVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /** 分类 1校级 2社团 3活动 4管理 */
    private Integer category;

    private String categoryText;

    /** 业务类型 */
    private String bizType;

    private String title;

    private String content;

    private String linkType;

    private Long linkId;

    /** 0未读 1已读 */
    private Integer isRead;

    private LocalDateTime createTime;
}
