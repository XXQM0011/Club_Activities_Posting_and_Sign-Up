package com.club.platform.constant;

import java.util.List;

/**
 * 站内通知分类常量
 * <p>分类决定前端通知中心 tab，以及该条通知对哪些角色有意义。
 * {@link #roles(int)} 返回空集合表示全体用户可见，非空表示仅这些角色可见。</p>
 */
public final class NoticeCategory {

    private NoticeCategory() {
    }

    /** 校级通知：管理员发布的系统公告，所有用户可见 */
    public static final int SCHOOL = 1;
    /** 社团通知：入社申请与审核结果 */
    public static final int CLUB = 2;
    /** 活动通知：报名申请与审核结果、活动发起签到 */
    public static final int ACTIVITY = 3;
    /** 管理通知：活动审核申请与审核结果，仅管理员/负责人可见 */
    public static final int MANAGE = 4;

    /**
     * 分类名称
     */
    public static String text(int category) {
        return switch (category) {
            case SCHOOL -> "校级通知";
            case CLUB -> "社团通知";
            case ACTIVITY -> "活动通知";
            case MANAGE -> "管理通知";
            default -> "未知通知";
        };
    }

    /**
     * 分类说明（前端 tab 悬浮提示用）
     */
    public static String desc(int category) {
        return switch (category) {
            case SCHOOL -> "管理员发布的系统公告，所有用户可见";
            case CLUB -> "收到入社申请的审核进度与结果";
            case ACTIVITY -> "收到报名审核结果与活动签到提醒";
            case MANAGE -> "管理员与负责人之间的活动审核消息";
            default -> "";
        };
    }

    /**
     * 可见角色列表，空集合表示全体可见
     */
    public static List<String> roles(int category) {
        return switch (category) {
            case MANAGE -> List.of(RoleCode.ADMIN, RoleCode.LEADER);
            default -> List.of();
        };
    }

    /**
     * 全部分类（按 code 升序）
     */
    public static List<Integer> all() {
        return List.of(SCHOOL, CLUB, ACTIVITY, MANAGE);
    }

    public static boolean isValid(Integer category) {
        return category != null && category >= SCHOOL && category <= MANAGE;
    }
}
