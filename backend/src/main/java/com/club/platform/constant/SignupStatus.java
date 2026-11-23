package com.club.platform.constant;

/**
 * 报名状态常量
 * <p>0待审核 → 1已通过 / 4已拒绝；名额已满时进入 3候补中；1/3 可转 2已取消</p>
 */
public final class SignupStatus {

    private SignupStatus() {
    }

    /** 待审核 */
    public static final int PENDING = 0;
    /** 已通过 */
    public static final int APPROVED = 1;
    /** 已取消 */
    public static final int CANCELLED = 2;
    /** 候补中 */
    public static final int WAITLIST = 3;
    /** 已拒绝 */
    public static final int REJECTED = 4;

    public static String text(Integer status) {
        if (status == null) {
            return "未知";
        }
        return switch (status) {
            case PENDING -> "待审核";
            case APPROVED -> "已通过";
            case CANCELLED -> "已取消";
            case WAITLIST -> "候补中";
            case REJECTED -> "已拒绝";
            default -> "未知";
        };
    }
}
