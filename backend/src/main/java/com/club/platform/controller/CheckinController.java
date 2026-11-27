package com.club.platform.controller;

import com.club.platform.common.PageResult;
import com.club.platform.common.Result;
import com.club.platform.constant.RoleCode;
import com.club.platform.dto.CheckinDTO;
import com.club.platform.dto.CheckinStartDTO;
import com.club.platform.security.annotation.OperationLog;
import com.club.platform.security.annotation.RequireRole;
import com.club.platform.service.CheckinService;
import com.club.platform.vo.CheckinCodeVO;
import com.club.platform.vo.CheckinVO;
import com.club.platform.vo.QrDecodeVO;
import com.club.platform.vo.ScanModeVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 签到接口
 */
@RestController
@RequestMapping("/api/checkin")
@RequiredArgsConstructor
public class CheckinController {

    private final CheckinService checkinService;

    /**
     * 查看签到会话（负责人/管理员，含二维码与签到码）
     */
    @GetMapping("/code/{activityId}")
    @RequireRole({RoleCode.LEADER, RoleCode.ADMIN})
    public Result<CheckinCodeVO> code(@PathVariable Long activityId) {
        return Result.success(checkinService.checkinCode(activityId));
    }

    /**
     * 发起签到（负责人/管理员）：自选签到方式 + 持续时长
     */
    @PostMapping("/start/{activityId}")
    @RequireRole({RoleCode.LEADER, RoleCode.ADMIN})
    @OperationLog(module = "签到管理", value = "发起签到")
    public Result<CheckinCodeVO> start(@PathVariable Long activityId,
                                       @RequestBody @Valid CheckinStartDTO dto) {
        return Result.success("签到已发起", checkinService.startSession(activityId, dto));
    }

    /**
     * 结束签到（负责人/管理员）
     */
    @PostMapping("/stop/{activityId}")
    @RequireRole({RoleCode.LEADER, RoleCode.ADMIN})
    @OperationLog(module = "签到管理", value = "结束签到")
    public Result<CheckinCodeVO> stop(@PathVariable Long activityId) {
        return Result.success("签到已结束", checkinService.stopSession(activityId));
    }

    /**
     * 学生签到：无条件签到只传 activityId；签到码/二维码签到需传 code
     */
    @PostMapping
    @OperationLog(module = "签到管理", value = "活动签到")
    public Result<CheckinVO> checkin(@RequestBody @Valid CheckinDTO dto) {
        return Result.success("签到成功", checkinService.checkin(dto.getActivityId(), dto.getCode()));
    }

    /**
     * 上传签到二维码图片并识别（不需要摄像头权限的扫码途径）
     * <p>小程序用 wx.chooseMedia 选图、网页用 input[type=file] 选图，
     * 上传到这里由后端 ZXing 解码，返回活动ID与签到码，前端再调 {@code POST /api/checkin} 完成签到。</p>
     */
    @PostMapping("/decode-qr")
    @OperationLog(module = "签到管理", value = "图片识别签到二维码", saveParams = false)
    public Result<QrDecodeVO> decodeQr(@RequestParam("file") MultipartFile file) {
        return Result.success(checkinService.decodeQrImage(file));
    }

    /**
     * 当前生效的二维码签到途径（不依赖活动，供学生端通用扫码入口使用）
     * <p>「扫码签到」在进入页面时还不知道会扫到哪个活动，但界面要先按全局配置
     * 决定展示「上传图片识别」还是「调用摄像头扫码」，因此单列一个无参接口。</p>
     */
    @GetMapping("/scan-mode")
    public Result<ScanModeVO> scanMode() {
        return Result.success(checkinService.scanMode());
    }

    /**
     * 当前登录用户在某活动的签到状态（学生端展示签到方式 / 已签到时间）
     */
    @GetMapping("/session/{activityId}")
    public Result<CheckinCodeVO> session(@PathVariable Long activityId) {
        return Result.success(checkinService.mySession(activityId));
    }

    /**
     * 负责人手动补签
     */
    @PostMapping("/manual/{signupId}")
    @RequireRole({RoleCode.LEADER, RoleCode.ADMIN})
    @OperationLog(module = "签到管理", value = "手动补签")
    public Result<Void> manual(@PathVariable Long signupId,
                               @RequestParam(required = false) String remark) {
        checkinService.manualCheckin(signupId, remark);
        return Result.success("补签成功", null);
    }

    /**
     * 我的签到记录
     */
    @GetMapping("/my")
    public Result<PageResult<CheckinVO>> my(@RequestParam(defaultValue = "1") int current,
                                           @RequestParam(defaultValue = "10") int size) {
        return Result.success(checkinService.myCheckins(current, size));
    }

    /**
     * 某活动签到情况
     */
    @GetMapping("/activity/{activityId}")
    @RequireRole({RoleCode.LEADER, RoleCode.ADMIN})
    public Result<PageResult<CheckinVO>> activityCheckins(@PathVariable Long activityId,
                                                         @RequestParam(defaultValue = "1") int current,
                                                         @RequestParam(defaultValue = "10") int size) {
        return Result.success(checkinService.activityCheckins(activityId, current, size));
    }

    /**
     * 未签到名单
     */
    @GetMapping("/activity/{activityId}/unchecked")
    @RequireRole({RoleCode.LEADER, RoleCode.ADMIN})
    public Result<List<CheckinVO>> unchecked(@PathVariable Long activityId) {
        return Result.success(checkinService.uncheckedList(activityId));
    }
}
