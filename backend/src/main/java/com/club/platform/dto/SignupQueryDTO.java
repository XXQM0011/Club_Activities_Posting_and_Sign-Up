package com.club.platform.dto;

import lombok.Data;

/**
 * 报名列表查询条件
 */
@Data
public class SignupQueryDTO {

    private Long activityId;

    private Long userId;

    private Integer status;

    /** 关键词：姓名/学号 */
    private String keyword;

    private Long current = 1L;

    private Long size = 10L;
}
