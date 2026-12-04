package com.club.platform.constant;

/**
 * 站内通知跳转类型常量
 * <p>{@code linkType} + {@code linkId} 决定前端点击通知后跳转的路由，
 * 后端只负责按契约约定存值，具体路由映射见前端。</p>
 */
public final class NoticeLinkType {

    private NoticeLinkType() {
    }

    /** 负责人 → 社团成员管理（linkId=clubId） */
    public static final String CLUB_APPLY_AUDIT = "club_apply_audit";
    /** 学生 → 我的社团（linkId=clubId） */
    public static final String CLUB_APPLY_RESULT = "club_apply_result";
    /** 活动审核（linkId=activityId） */
    public static final String ACTIVITY_AUDIT = "activity_audit";
    /** 报名审核（linkId=activityId） */
    public static final String SIGNUP_AUDIT = "signup_audit";
    /** 报名结果（linkId=activityId） */
    public static final String SIGNUP_RESULT = "signup_result";
    /** 发起签到（linkId=activityId） */
    public static final String CHECKIN_START = "checkin_start";
    /** 系统公告详情（linkId=noticeId） */
    public static final String NOTICE = "notice";
    /** 社团详情（linkId=clubId） */
    public static final String CLUB = "club";
    /** 活动详情（linkId=activityId） */
    public static final String ACTIVITY = "activity";
}
