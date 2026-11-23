package com.club.platform.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 管理端用户视图
 */
@Data
public class UserVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private String username;

    private String realName;

    private String studentNo;

    private Integer gender;

    private String phone;

    private String email;

    private String avatar;

    private String college;

    private String major;

    private String className;

    private Integer status;

    private LocalDateTime lastLoginTime;

    private LocalDateTime createTime;

    private List<String> roles;

    private List<String> roleNames;
}
