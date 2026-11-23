package com.club.platform.vo;

import lombok.Data;

/**
 * 二维码图片识别结果
 * <p>学生上传签到二维码图片后，后端用 ZXing 解码出码内容，
 * 再把活动ID与签到码回给前端，由前端继续走「签到」接口。</p>
 */
@Data
public class QrDecodeVO {

    /** 是否识别成功 */
    private Boolean valid;

    /** 识别出的原始文本（用于排查） */
    private String rawContent;

    /** 二维码类型，期望为 club-checkin */
    private String type;

    /** 二维码中的活动ID */
    private Long activityId;

    /** 二维码中的签到码 */
    private String code;

    /** 活动标题（便于前端提示「识别到活动：xxx」） */
    private String activityTitle;

    /** 签到方式文案 */
    private String checkinModeText;

    /** 签到窗口状态：未发起 / 未开始 / 进行中 / 已结束 */
    private String windowStatus;
}
