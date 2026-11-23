package com.club.platform.constant;

/**
 * 签到方式常量（活动级签到会话的签到方式）
 * <p>由社团负责人发起签到时自行选择，学生端据此决定签到交互形态。</p>
 */
public final class CheckinMode {

    private CheckinMode() {
    }

    /** 无条件签到：学生点按钮即可完成签到，无需任何凭证 */
    public static final int FREE = 1;
    /** 签到码签到：负责人设置签到码，学生输入正确签到码才能签到 */
    public static final int CODE = 2;
    /** 二维码签到：负责人发起后才生成二维码，学生用摄像头扫码签到 */
    public static final int QRCODE = 3;

    public static String text(Integer mode) {
        if (mode == null) {
            return "未开启";
        }
        return switch (mode) {
            case FREE -> "无条件签到";
            case CODE -> "签到码签到";
            case QRCODE -> "二维码签到";
            default -> "未知";
        };
    }

    /**
     * 该方式是否需要签到凭证（签到码 / 二维码内容）
     */
    public static boolean needCredential(Integer mode) {
        return mode != null && (mode == CODE || mode == QRCODE);
    }

    public static boolean isValid(Integer mode) {
        return mode != null && (mode == FREE || mode == CODE || mode == QRCODE);
    }
}
