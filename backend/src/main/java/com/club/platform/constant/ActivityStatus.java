package com.club.platform.constant;

/**
 * 活动状态常量
 * <p>0草稿 → 1待审核 → (2已驳回 | 7审核不通过 | 3报名中) → 4进行中 → 5已结束，另有 6已取消</p>
 * <p>2 与 7 的区别：2 已驳回允许负责人修改后重新提交；7 审核不通过是终态，不允许再提交。</p>
 */
public final class ActivityStatus {

    private ActivityStatus() {
    }

    /** 草稿 */
    public static final int DRAFT = 0;
    /** 待审核 */
    public static final int PENDING = 1;
    /** 已驳回（可修改后重新提交） */
    public static final int REJECTED = 2;
    /** 报名中（审核通过即进入） */
    public static final int SIGNUP_OPEN = 3;
    /** 进行中 */
    public static final int ONGOING = 4;
    /** 已结束 */
    public static final int FINISHED = 5;
    /** 已取消 */
    public static final int CANCELLED = 6;
    /** 审核不通过（终态，不允许修改与重新提交） */
    public static final int DENIED = 7;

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
            case DENIED -> "审核不通过";
            default -> "未知";
        };
    }

    /**
     * 是否是可编辑并重新提交审核的状态
     */
    public static boolean isResubmittable(Integer status) {
        return status != null && (status == DRAFT || status == REJECTED);
    }

    /**
     * 是否是审核不通过的终态
     */
    public static boolean isDenied(Integer status) {
        return status != null && status == DENIED;
    }

    /**
     * 是否尚未对外公开（草稿、待审核、已驳回、审核不通过）
     */
    public static boolean isUnpublished(Integer status) {
        return status != null
                && (status == DRAFT || status == PENDING || status == REJECTED || status == DENIED);
    }
}