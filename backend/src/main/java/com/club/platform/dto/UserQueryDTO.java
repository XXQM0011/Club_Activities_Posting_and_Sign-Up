package com.club.platform.dto;

import lombok.Data;

/**
 * 用户列表查询条件（管理员）
 */
@Data
public class UserQueryDTO {

    private String keyword;

    private Integer status;

    /** 角色编码筛选：ADMIN / LEADER / STUDENT */
    private String roleCode;

    private Long current = 1L;

    private Long size = 10L;
}
