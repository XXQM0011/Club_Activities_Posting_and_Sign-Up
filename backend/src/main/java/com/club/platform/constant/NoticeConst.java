package com.club.platform.constant;

/**
 * 通知/公告类型与常量
 */
public final class NoticeConst {

    private NoticeConst() {
    }

    /** 系统公告 */
    public static final int TYPE_SYSTEM = 1;
    /** 社团通知 */
    public static final int TYPE_CLUB = 2;

    /** 草稿 */
    public static final int STATUS_DRAFT = 0;
    /** 已发布 */
    public static final int STATUS_PUBLISHED = 1;
    /** 已下线 */
    public static final int STATUS_OFFLINE = 2;
}
