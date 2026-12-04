package com.club.platform.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 站内通知实体
 * <p>一条通知只属于一个接收人。通知由各业务埋点异步产生，
 * 推送失败不影响主业务（详见 {@code NotificationService}）。</p>
 */
@Data
@TableName("user_notice")
public class UserNotice implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 接收人用户ID */
    private Long userId;

    /** 分类 1校级通知 2社团通知 3活动通知 4管理通知 */
    private Integer category;

    /** 业务类型，见 {@code constant.NoticeBizType} */
    private String bizType;

    private String title;

    /** 摘要（纯文本，不含 HTML） */
    private String content;

    /** 跳转类型，见 {@code constant.NoticeLinkType} */
    private String linkType;

    /** 跳转业务ID */
    private Long linkId;

    /** 0未读 1已读 */
    private Integer isRead;

    private LocalDateTime readTime;

    @TableLogic
    @TableField(select = false)
    private Integer deleted;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
