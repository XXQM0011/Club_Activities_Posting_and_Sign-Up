package com.club.platform.security;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 登录用户上下文对象（从 JWT 解析而来，不查库）
 */
@Data
public class LoginUser implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long userId;

    private String username;

    private String realName;

    private Set<String> roles = new HashSet<>();

    private Set<String> permissions = new HashSet<>();

    public boolean hasRole(String roleCode) {
        return roles != null && roles.contains(roleCode);
    }

    public boolean hasAnyRole(String... codes) {
        if (roles == null || codes == null) {
            return false;
        }
        for (String code : codes) {
            if (roles.contains(code)) {
                return true;
            }
        }
        return false;
    }

    public boolean hasPermission(String permCode) {
        return permissions != null && permissions.contains(permCode);
    }

    /**
     * 是否为系统管理员
     */
    public boolean isAdmin() {
        return hasRole("ADMIN");
    }

    public static LoginUser of(Long userId, String username, List<String> roles, List<String> perms) {
        LoginUser user = new LoginUser();
        user.setUserId(userId);
        user.setUsername(username);
        user.setRoles(roles == null ? Collections.emptySet() : new HashSet<>(roles));
        user.setPermissions(perms == null ? Collections.emptySet() : new HashSet<>(perms));
        return user;
    }
}
