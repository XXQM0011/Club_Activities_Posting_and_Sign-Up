package com.club.platform.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 活动签到会话视图（负责人签到管理页 / 学生签到页共用）
 */
@Data
public class CheckinCodeVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long activityId;

    private String title;

    /** 签到方式 1无条件 2签到码 3二维码（null 表示尚未发起签到） */
    private Integer checkinMode;

    /** 签到方式中文名 */
    private String checkinModeText;

    /** 是否已发起签到（负责人点过「发起签到」） */
    private Boolean active;

    /** 当前是否处于签到时间窗内 */
    private Boolean inWindow;

    /** 签到进行状态文案：未发起 / 未开始 / 进行中 / 已结束 */
    private String windowStatus;

    /** 签到码明文（仅签到码/二维码方式下返回给负责人；学生对无条件签到返回 null） */
    private String code;

    /** 学生端是否需要输入签到码 */
    private Boolean needCode;

    /** 学生端是否需要扫码 */
    private Boolean needScan;

    /** 二维码扫码途径：image 仅上传图片 / camera 仅摄像头 / both 两者都提供 */
    private String qrScanMode;

    /** 扫码途径说明文案 */
    private String qrScanModeText;

    /** 是否提供「上传图片识别二维码」入口 */
    private Boolean allowImageScan;

    /** 是否提供「摄像头扫码」入口 */
    private Boolean allowCameraScan;

    /** 二维码内容（JSON 字符串） */
    private String qrContent;

    /** 二维码图片 Base64（data:image/png;base64,...） */
    private String qrBase64;

    /** 签到开始时间 */
    private LocalDateTime startTime;

    /** 签到结束时间 */
    private LocalDateTime endTime;

    /** 签到开始时间（格式化，兼容旧前端字段） */
    private String openTime;

    /** 签到结束时间（格式化，兼容旧前端字段） */
    private String closeTime;

    /** 已签到人数 */
    private Integer checkedInCount;

    /** 应签到人数（已通过报名数） */
    private Integer shouldCheckinCount;

    /** 当前登录学生的签到时间（已签到才有值） */
    private LocalDateTime myCheckinTime;
}
