package com.club.platform.constant;

/**
 * 活动状态常量
 * <p>0草稿 → 1待审核 → (2已驳回 | 3报名中) → 4进行中 → 5已结束，另有 6已取消</p>
 */
public final class ActivityStatus {

    private ActivityStatus() {
    }

    /** 草稿 */
    public static final int DRAFT = 0;
    /** 待审核 */
    public static final int PENDING = 1;
    /** 已驳回 */
    public static final int REJECTED = 2;
    /** 报名中（审核通过即进入） */
    public static final int SIGNUP_OPEN = 3;
    /** 进行中 */
    public static final int ONGOING = 4;
    /** 已结束 */
    public static final int FINISHED = 5;
    /** 已取消 */
    public static final int CANCELLED = 6;

    public static String text(Integer status) {
        if (status == null) {
            return "未知";
        }
        return switch (status) {
            case DRAFT -> "草稿";
            case PENDING -> "待审核";
            case REJECTED -> "已驳回";
            case SIGNUP_OPEN -> "报名中";
            case ONGOING -> "进行中";
            case FINISHED -> "已结束";
            case CANCELLED -> "已取消";
            default -> "未知";
        };
    }
}
