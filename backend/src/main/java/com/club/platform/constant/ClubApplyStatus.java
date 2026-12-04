package com.club.platform.constant;

/**
 * 社团加入申请状态常量
 */
public final class ClubApplyStatus {

    private ClubApplyStatus() {
    }

    /** 待审核 */
    public static final int PENDING = 0;
    /** 已通过 */
    public static final int APPROVED = 1;
    /** 已拒绝 */
    public static final int REJECTED = 2;
}
