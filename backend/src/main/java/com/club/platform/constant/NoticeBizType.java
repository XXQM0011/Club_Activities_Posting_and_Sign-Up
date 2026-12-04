package com.club.platform.constant;

/**
 * 站内通知业务类型常量
 * <p>前端只用于展示分组，不参与业务判断，后端原样存、原样返回。</p>
 */
public final class NoticeBizType {

    private NoticeBizType() {
    }

    /** 学生提交入社申请 */
    public static final String CLUB_APPLY_SUBMIT = "club_apply_submit";
    /** 入社申请审核结果 */
    public static final String CLUB_APPLY_RESULT = "club_apply_result";
    /** 学生提交需审核的报名 */
    public static final String SIGNUP_SUBMIT = "signup_submit";
    /** 报名审核结果 */
    public static final String SIGNUP_RESULT = "signup_result";
    /** 活动发起签到 */
    public static final String CHECKIN_START = "checkin_start";
    /** 负责人提交活动审核 */
    public static final String ACTIVITY_SUBMIT = "activity_submit";
    /** 活动审核结果 */
    public static final String ACTIVITY_AUDIT = "activity_audit";
    /** 管理员发布系统公告 */
    public static final String SYSTEM_NOTICE = "system_notice";
}
