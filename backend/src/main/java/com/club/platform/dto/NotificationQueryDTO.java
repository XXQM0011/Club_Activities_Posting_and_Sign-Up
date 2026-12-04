package com.club.platform.dto;

import lombok.Data;

/**
 * 站内通知分页查询条件
 */
@Data
public class NotificationQueryDTO {

    /** 分类 1校级 2社团 3活动 4管理，空为全部 */
    private Integer category;

    /** 0未读 1已读，空为全部 */
    private Integer isRead;

    /** 标题模糊 */
    private String keyword;

    private Long current = 1L;

    private Long size = 10L;
}
