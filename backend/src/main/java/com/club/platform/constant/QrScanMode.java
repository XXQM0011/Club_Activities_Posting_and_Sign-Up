package com.club.platform.constant;

/**
 * 二维码签到的扫码途径
 * <p>小程序/网页都支持两种途径，二者实现保留，可通过配置一键切换：</p>
 * <ul>
 *     <li>{@link #IMAGE}：从相册选择 / 上传二维码图片，由后端 ZXing 解码；</li>
 *     <li>{@link #CAMERA}：调用摄像头实时扫码（小程序 wx.scanCode，网页 BarcodeDetector）；</li>
 *     <li>{@link #BOTH}：两种都显示，由学生自己选。</li>
 * </ul>
 */
public final class QrScanMode {

    /** 仅上传图片识别 */
    public static final String IMAGE = "image";

    /** 仅摄像头扫码 */
    public static final String CAMERA = "camera";

    /** 两种途径都提供 */
    public static final String BOTH = "both";

    private QrScanMode() {
    }

    public static boolean isValid(String mode) {
        return IMAGE.equals(mode) || CAMERA.equals(mode) || BOTH.equals(mode);
    }

    /**
     * 归一化：非法值一律回退为 image
     */
    public static String normalize(String mode) {
        if (mode == null) {
            return IMAGE;
        }
        String v = mode.trim().toLowerCase();
        return isValid(v) ? v : IMAGE;
    }

    public static String text(String mode) {
        return switch (normalize(mode)) {
            case CAMERA -> "摄像头扫码";
            case BOTH -> "图片识别 / 摄像头扫码";
            default -> "上传图片识别";
        };
    }

    /** 是否提供图片识别入口 */
    public static boolean allowImage(String mode) {
        String v = normalize(mode);
        return IMAGE.equals(v) || BOTH.equals(v);
    }

    /** 是否提供摄像头扫码入口 */
    public static boolean allowCamera(String mode) {
        String v = normalize(mode);
        return CAMERA.equals(v) || BOTH.equals(v);
    }
}
