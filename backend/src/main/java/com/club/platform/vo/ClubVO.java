package com.club.platform.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 社团视图
 */
@Data
public class ClubVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private String name;

    private Long categoryId;

    private String categoryName;

    private String logo;

    private String intro;

    private Long presidentId;

    private String presidentName;

    private Integer memberCount;

    private Integer status;

    private LocalDateTime createTime;

    /** 该社团已发布活动数 */
    private Long activityCount;
}
