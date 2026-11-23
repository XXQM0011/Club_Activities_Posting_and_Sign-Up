package com.club.platform.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 社团成员视图
 */
@Data
public class ClubMemberVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long userId;

    private String username;

    private String realName;

    private String studentNo;

    private String college;

    private String major;

    private String className;

    private String avatar;

    /** 1成员 2负责人 */
    private Integer role;

    private Integer status;
}
