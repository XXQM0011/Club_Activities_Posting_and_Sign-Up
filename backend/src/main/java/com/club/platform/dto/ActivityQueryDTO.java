package com.club.platform.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 活动列表查询条件
 */
@Data
public class ActivityQueryDTO {

    private String keyword;

    private Long categoryId;

    private Long clubId;

    /** 单个状态 */
    private Integer status;

    /** 多状态筛选，逗号分隔，如 "3,4" */
    private String statuses;

    /** 时间范围筛选：startDate ~ endDate */
    private LocalDateTime startDate;

    private LocalDateTime endDate;

    /** 只看我负责的社团的活动 */
    private Boolean mine;

    /** 只看我报名的活动 */
    private Boolean joined;

    /** 排序字段：createTime / startTime / enrolledCount */
    private String sortBy = "createTime";

    /** asc / desc */
    private String sortOrder = "desc";

    private Long current = 1L;

    private Long size = 10L;
}
