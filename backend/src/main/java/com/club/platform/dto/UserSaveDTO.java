package com.club.platform.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/**
 * 管理员新增/编辑用户请求
 */
@Data
public class UserSaveDTO {

    private Long id;

    @NotBlank(message = "账号不能为空")
    private String username;

    /** 新增时必填，编辑时留空表示不修改 */
    private String password;

    private String realName;

    private String studentNo;

    private Integer gender;

    private String phone;

    private String email;

    private String college;

    private String major;

    private String className;

    private String avatar;

    @NotNull(message = "状态不能为空")
    private Integer status;

    /** 角色编码列表 */
    private List<String> roles;
}
