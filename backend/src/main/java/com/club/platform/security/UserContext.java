package com.club.platform.security;

import com.club.platform.common.BusinessException;
import com.club.platform.common.ResultCode;

/**
 * 当前登录用户上下文（ThreadLocal 持有）
 * <p>必须在请求结束时调用 {@link #clear()} 防止线程池复用导致身份串号。</p>
 */
public final class UserContext {

    private static final ThreadLocal<LoginUser> HOLDER = new ThreadLocal<>();

    private UserContext() {
    }

    public static void set(LoginUser user) {
        HOLDER.set(user);
    }

    public static LoginUser get() {
        return HOLDER.get();
    }

    /**
     * 获取当前用户，未登录抛 401
     */
    public static LoginUser require() {
        LoginUser user = HOLDER.get();
        if (user == null || user.getUserId() == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED);
        }
        return user;
    }

    public static Long getUserId() {
        return require().getUserId();
    }

    /**
     * 获取当前用户ID，未登录返回 null（用于匿名可访问但登录后需个性化的接口）
     */
    public static Long getUserIdOrNull() {
        LoginUser user = HOLDER.get();
        return user == null ? null : user.getUserId();
    }

    public static boolean isAdmin() {
        LoginUser user = HOLDER.get();
        return user != null && user.hasRole(com.club.platform.constant.RoleCode.ADMIN);
    }

    public static void clear() {
        HOLDER.remove();
    }
}
