package com.club.platform.vo;

import lombok.Data;

/**
 * 二维码签到的扫码途径配置（与具体活动无关）
 * <p>学生端的「扫码签到」是一个通用入口，此时还不知道会扫到哪个活动，
 * 但界面要按全局配置先决定展示「上传图片识别」还是「调用摄像头扫码」，
 * 所以需要这个不依赖 activityId 的接口。</p>
 */
@Data
public class ScanModeVO {

    /** image / camera / both */
    private String qrScanMode;

    /** 中文说明，便于界面直接展示 */
    private String qrScanModeText;

    /** 是否提供「上传图片识别」入口 */
    private Boolean allowImageScan;

    /** 是否提供「摄像头扫码」入口 */
    private Boolean allowCameraScan;
}
