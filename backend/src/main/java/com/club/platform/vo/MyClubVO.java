package com.club.platform.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 我加入的社团视图（学生端「我的社团」）
 */
@Data
public class MyClubVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 社团ID */
    private Long id;

    private String name;

    private Long categoryId;

    private String categoryName;

    private String logo;

    private String intro;

    /** 社团负责人ID */
    private Long presidentId;

    /** 社团负责人姓名 */
    private String presidentName;

    private Integer memberCount;

    /** 社团状态 1正常 0待审核 2停用 */
    private Integer status;

    /** 我在社团内的角色 1成员 2负责人 */
    private Integer myRole;

    /** 我加入该社团的时间 */
    private LocalDateTime joinTime;

    /** 该社团已发布活动数 */
    private Long activityCount;
}
