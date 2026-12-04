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

    /** 当前登录用户在该社团的入社申请状态：null=无记录，0=待审核，1=已通过，2=已拒绝 */
    private Integer myApplyStatus;

    /** 待审核入社申请数（仅社团负责人与管理员可见） */
    private Long pendingApplyCount;
}
