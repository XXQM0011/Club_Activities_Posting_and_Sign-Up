package com.club.platform.dto;

import lombok.Data;

/**
 * 公告查询条件
 */
@Data
public class NoticeQueryDTO {

    private String keyword;

    private Integer type;

    private Long clubId;

    private Integer status;

    private Long current = 1L;

    private Long size = 10L;
}
