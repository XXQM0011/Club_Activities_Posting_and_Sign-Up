package com.club.platform.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 当前登录用户信息
 */
@Data
public class UserInfoVO implements Serializable {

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

    private List<String> permissions;

    /** 作为负责人的社团ID列表 */
    private List<Long> leaderClubIds;
}
