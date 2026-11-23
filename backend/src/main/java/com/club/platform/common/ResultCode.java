package com.club.platform.common;

import lombok.Getter;

/**
 * 统一响应状态码
 */
@Getter
public enum ResultCode {

    SUCCESS(200, "操作成功"),
    BAD_REQUEST(400, "请求参数有误"),
    UNAUTHORIZED(401, "登录已失效，请重新登录"),
    FORBIDDEN(403, "没有操作权限"),
    NOT_FOUND(404, "请求的资源不存在"),
    METHOD_NOT_ALLOWED(405, "请求方法不支持"),
    CONFLICT(409, "数据状态冲突，请刷新后重试"),
    ERROR(500, "服务器内部错误"),

    // ---------- 业务码 ----------
    LOGIN_FAILED(1001, "账号或密码错误"),
    ACCOUNT_DISABLED(1002, "账号已被禁用，请联系管理员"),
    TOKEN_INVALID(1003, "登录凭证无效"),
    USERNAME_EXISTS(1004, "账号已存在"),
    STUDENT_NO_EXISTS(1005, "学号已被注册"),
    OLD_PASSWORD_ERROR(1006, "原密码不正确"),

    ACTIVITY_NOT_FOUND(2001, "活动不存在"),
    ACTIVITY_STATUS_ERROR(2002, "当前活动状态不允许该操作"),
    ACTIVITY_FULL(2003, "报名人数已满，已加入候补队列"),
    ACTIVITY_SIGNUP_CLOSED(2004, "报名通道未开放或已关闭"),
    ACTIVITY_ALREADY_SIGNUP(2005, "你已报名该活动"),
    ACTIVITY_NOT_AUDIT_TARGET(2006, "仅待审核状态的活动可以审核"),
    ACTIVITY_TIME_CONFLICT(2007, "活动时间设置不合理"),

    SIGNUP_NOT_FOUND(3001, "报名记录不存在"),
    SIGNUP_STATUS_ERROR(3002, "报名状态不允许该操作"),
    NOT_SIGNUP_USER(3003, "仅报名本人可以操作"),
    NOT_CLUB_LEADER(3004, "仅本社团负责人可以操作"),

    CHECKIN_CODE_ERROR(4001, "签到码无效"),
    CHECKIN_TIME_ERROR(4002, "不在签到时间范围内"),
    CHECKIN_NOT_SIGNED_UP(4003, "未报名成功，无法签到"),
    CHECKIN_ALREADY(4004, "你已完成签到"),

    COMMENT_NOT_ALLOWED(5001, "活动结束后且已签到方可评价"),
    COMMENT_ALREADY(5002, "你已评价过该活动"),

    CLUB_NOT_FOUND(6001, "社团不存在"),
    CATEGORY_IN_USE(6002, "该分类下存在数据，无法删除"),

    FILE_TYPE_ERROR(7001, "文件类型不支持"),
    FILE_EMPTY(7002, "上传文件为空"),
    FILE_TOO_LARGE(7003, "文件大小超出限制");

    private final int code;
    private final String message;

    ResultCode(int code, String message) {
        this.code = code;
        this.message = message;
    }
}
