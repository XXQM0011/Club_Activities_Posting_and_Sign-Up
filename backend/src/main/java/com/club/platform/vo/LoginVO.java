package com.club.platform.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 登录响应
 */
@Data
public class LoginVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String token;

    private Long userId;

    private String username;

    private String realName;

    private String avatar;

    private List<String> roles;

    private List<String> permissions;

    /** token 有效期（秒） */
    private Long expiresIn;
}
