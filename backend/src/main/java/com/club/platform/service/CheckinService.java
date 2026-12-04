package com.club.platform.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.EncodeHintType;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.MultiFormatWriter;
import com.google.zxing.NotFoundException;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.common.HybridBinarizer;
import com.club.platform.common.BusinessException;
import com.club.platform.common.PageResult;
import com.club.platform.common.ResultCode;
import com.club.platform.constant.ActivityStatus;
import com.club.platform.constant.CheckinMode;
import com.club.platform.constant.NoticeBizType;
import com.club.platform.constant.NoticeCategory;
import com.club.platform.constant.NoticeLinkType;
import com.club.platform.constant.QrScanMode;
import com.club.platform.constant.SignupStatus;
import com.club.platform.dto.CheckinStartDTO;
import com.club.platform.entity.Activity;
import com.club.platform.entity.ActivityCheckin;
import com.club.platform.entity.ActivitySignup;
import com.club.platform.entity.SysUser;
import com.club.platform.mapper.ActivityCheckinMapper;
import com.club.platform.mapper.ActivityMapper;
import com.club.platform.mapper.ActivitySignupMapper;
import com.club.platform.mapper.SysUserMapper;
import com.club.platform.security.UserContext;
import com.club.platform.vo.CheckinCodeVO;
import com.club.platform.vo.CheckinVO;
import com.club.platform.vo.QrDecodeVO;
import com.club.platform.vo.ScanModeVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 签到服务
 * <p>签到由负责人主动「发起」，三种方式：</p>
 * <ul>
 *     <li>无条件签到（{@link CheckinMode#FREE}）：学生点一下按钮即可完成；</li>
 *     <li>签到码签到（{@link CheckinMode#CODE}）：负责人自定义或系统生成签到码，学生输入正确才可完成；</li>
 *     <li>二维码签到（{@link CheckinMode#QRCODE}）：负责人展示二维码，学生扫码后完成。</li>
 * </ul>
 * <p>签到时间窗由负责人发起时指定持续时长（默认 30 分钟），不再依赖活动开始时间。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CheckinService {

    private static final DateTimeFormatter DTF = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /** 默认签到持续时长（分钟） */
    private static final int DEFAULT_DURATION_MINUTES = 30;

    /** 解析二维码 JSON 用 */
    private static final ObjectMapper JSON_MAPPER = new ObjectMapper();

    private final ActivityMapper activityMapper;
    private final ActivitySignupMapper signupMapper;
    private final ActivityCheckinMapper checkinMapper;
    private final SysUserMapper userMapper;
    private final ClubService clubService;
    private final ActivityService activityService;
    private final CacheService cacheService;
    private final NotificationService notificationService;

    @Value("${club.signup.checkin-before-minutes:60}")
    private int checkinBeforeMinutes;

    @Value("${club.signup.checkin-after-minutes:120}")
    private int checkinAfterMinutes;

    /**
     * 二维码签到的扫码途径：image 仅上传图片 / camera 仅摄像头 / both 两者都提供
     * <p>由 scripts\switch-qr-scan.ps1 一键改写 application.yml 后重启生效。</p>
     */
    @Value("${club.checkin.qr-scan-mode:image}")
    private String qrScanMode;

    // ==================== 负责人：发起 / 结束 / 查询签到会话 ====================

    /**
     * 发起签到（或重新发起）
     * <p>幂等语义：重复调用会把签到窗口重置为「现在 ~ 现在 + duration」。</p>
     */
    @Transactional(rollbackFor = Exception.class)
    public CheckinCodeVO startSession(Long activityId, CheckinStartDTO dto) {
        Activity activity = requireLeaderActivity(activityId);
        assertCheckinable(activity);

        int mode = dto.getMode();
        if (!CheckinMode.isValid(mode)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "签到方式不合法");
        }
        int duration = dto.getDurationMinutes() == null || dto.getDurationMinutes() <= 0
                ? DEFAULT_DURATION_MINUTES : dto.getDurationMinutes();

        LocalDateTime now = LocalDateTime.now().withNano(0);
        activity.setCheckinMode(mode);
        activity.setCheckinStartTime(now);
        activity.setCheckinEndTime(now.plusMinutes(duration));

        // 签到码：无条件签到不需要码；签到码方式支持负责人自定义；二维码方式由系统生成
        if (mode == CheckinMode.FREE) {
            activity.setCheckinCode(null);
        } else if (mode == CheckinMode.CODE && dto.getCode() != null && !dto.getCode().isBlank()) {
            String custom = dto.getCode().trim();
            if (custom.length() > 64) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "签到码长度不能超过 64 个字符");
            }
            activity.setCheckinCode(custom);
        } else {
            activity.setCheckinCode(activityService.generateCheckinCode());
        }

        activityMapper.updateById(activity);
        log.info("发起签到 activityId={} mode={} duration={}min", activityId, mode, duration);

        // 埋点：通知该活动已通过审核的报名学生（一次 selectList 取 userId，失败不影响签到）
        try {
            List<Long> userIds = signupMapper.selectList(new LambdaQueryWrapper<ActivitySignup>()
                            .select(ActivitySignup::getUserId)
                            .eq(ActivitySignup::getActivityId, activityId)
                            .eq(ActivitySignup::getStatus, SignupStatus.APPROVED))
                    .stream().map(ActivitySignup::getUserId).distinct().collect(Collectors.toList());
            notificationService.pushUsers(userIds, NoticeCategory.ACTIVITY, NoticeBizType.CHECKIN_START,
                    "签到已开始",
                    "活动《" + activity.getTitle() + "》签到已开始，请在 "
                            + activity.getCheckinEndTime().format(DTF) + " 前完成签到",
                    NoticeLinkType.CHECKIN_START, activityId);
        } catch (Exception e) {
            log.warn("推送签到开始通知失败 activityId={}：{}", activityId, e.getMessage());
        }

        return buildCodeVO(activity, true);
    }

    /**
     * 结束当前签到
     */
    @Transactional(rollbackFor = Exception.class)
    public CheckinCodeVO stopSession(Long activityId) {
        Activity activity = requireLeaderActivity(activityId);
        if (activity.getCheckinMode() == null) {
            throw new BusinessException(ResultCode.CHECKIN_CODE_ERROR, "当前活动还没有发起签到");
        }
        LocalDateTime now = LocalDateTime.now().withNano(0);
        LocalDateTime end = activity.getCheckinEndTime();
        if (end == null || now.isBefore(end)) {
            activity.setCheckinEndTime(now);
            activityMapper.updateById(activity);
        }
        log.info("结束签到 activityId={}", activityId);
        return buildCodeVO(activity, true);
    }

    /**
     * 负责人查看签到会话（含二维码、签到码、统计）
     */
    public CheckinCodeVO checkinCode(Long activityId) {
        Activity activity = requireLeaderActivity(activityId);
        return buildCodeVO(activity, true);
    }

    /**
     * 学生/任意登录用户查看某活动的签到会话状态（不含签到码明文）
     */
    public CheckinCodeVO sessionInfo(Long activityId) {
        Activity activity = activityMapper.selectById(activityId);
        if (activity == null) {
            throw new BusinessException(ResultCode.ACTIVITY_NOT_FOUND);
        }
        return buildCodeVO(activity, false);
    }

    // ==================== 学生：签到 ====================

    /**
     * 学生签到
     * <p>无条件签到只需 activityId；签到码/二维码签到必须带 code。</p>
     */
    @Transactional(rollbackFor = Exception.class)
    public CheckinVO checkin(Long activityId, String code) {
        Long userId = UserContext.getUserId();
        Activity activity = resolveActivity(activityId, code);

        if (activity.getStatus() == ActivityStatus.CANCELLED) {
            throw new BusinessException(ResultCode.ACTIVITY_STATUS_ERROR, "活动已取消，无法签到");
        }

        Integer mode = activity.getCheckinMode();
        if (mode == null) {
            throw new BusinessException(ResultCode.CHECKIN_CODE_ERROR, "负责人还没有发起签到");
        }

        // 时间窗校验：以负责人发起的签到窗口为准
        LocalDateTime open = activity.getCheckinStartTime();
        LocalDateTime close = activity.getCheckinEndTime();
        LocalDateTime now = LocalDateTime.now().withNano(0);
        if (open == null || close == null) {
            throw new BusinessException(ResultCode.CHECKIN_CODE_ERROR, "负责人还没有发起签到");
        }
        if (now.isBefore(open)) {
            throw new BusinessException(ResultCode.CHECKIN_TIME_ERROR,
                    "签到尚未开始，" + open.format(DTF) + " 开放");
        }
        if (!now.isBefore(close)) {
            throw new BusinessException(ResultCode.CHECKIN_TIME_ERROR,
                    "签到已于 " + close.format(DTF) + " 结束，请联系负责人补签");
        }

        // 凭证校验：签到码方式要求 code 与活动签到码一致；二维码方式亦然（二维码内容里带着码）
        if (CheckinMode.needCredential(mode)) {
            String expected = activity.getCheckinCode();
            if (expected == null || expected.isBlank()) {
                throw new BusinessException(ResultCode.CHECKIN_CODE_ERROR, "负责人还没有发起签到");
            }
            if (code == null || code.isBlank()) {
                throw new BusinessException(ResultCode.CHECKIN_CODE_ERROR,
                        mode == CheckinMode.CODE ? "请输入签到码" : "请扫描负责人展示的签到二维码");
            }
            if (!expected.equals(code.trim())) {
                throw new BusinessException(ResultCode.CHECKIN_CODE_ERROR);
            }
        }

        // 报名校验（必须已通过）
        ActivitySignup signup = signupMapper.selectApprovedSignup(activity.getId(), userId);
        if (signup == null) {
            throw new BusinessException(ResultCode.CHECKIN_NOT_SIGNED_UP);
        }
        if (signup.getCheckinStatus() != null && signup.getCheckinStatus() == 1) {
            throw new BusinessException(ResultCode.CHECKIN_ALREADY);
        }

        int checkinType = toCheckinType(mode);
        ActivityCheckin checkin = saveCheckin(activity.getId(), signup.getId(), userId, checkinType, 1, null);
        signupMapper.markCheckedIn(signup.getId());
        log.info("签到成功 activityId={} userId={} mode={} checkinId={}",
                activity.getId(), userId, mode, checkin.getId());
        cacheService.evictStatsAfterCommit();

        return toCheckinVO(checkin, activity, userMapper.selectById(userId));
    }

    /**
     * 定位活动：优先用签到码反查（兼容旧版扫码直接传 code），否则用 activityId
     */
    private Activity resolveActivity(Long activityId, String code) {
        if (code != null && !code.isBlank()) {
            Activity byCode = activityMapper.selectOne(new LambdaQueryWrapper<Activity>()
                    .eq(Activity::getCheckinCode, code.trim())
                    .last("LIMIT 1"));
            if (byCode != null) {
                return byCode;
            }
            if (activityId == null) {
                throw new BusinessException(ResultCode.CHECKIN_CODE_ERROR);
            }
        }
        if (activityId == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "缺少活动ID或签到码");
        }
        Activity activity = activityMapper.selectById(activityId);
        if (activity == null) {
            throw new BusinessException(ResultCode.ACTIVITY_NOT_FOUND);
        }
        return activity;
    }

    /**
     * 签到方式 → 签到记录类型（1二维码 2人工补签 3无条件 4签到码）
     */
    private int toCheckinType(Integer mode) {
        if (mode == null) {
            return 1;
        }
        return switch (mode) {
            case CheckinMode.FREE -> 3;
            case CheckinMode.CODE -> 4;
            default -> 1;
        };
    }

    /**
     * 插入签到记录
     */
    private ActivityCheckin saveCheckin(Long activityId, Long signupId, Long userId,
                                        int type, int status, String remark) {
        ActivityCheckin checkin = new ActivityCheckin();
        checkin.setActivityId(activityId);
        checkin.setSignupId(signupId);
        checkin.setUserId(userId);
        checkin.setCheckinTime(LocalDateTime.now());
        checkin.setCheckinType(type);
        checkin.setStatus(status);
        checkin.setRemark(remark);
        checkinMapper.insert(checkin);
        return checkin;
    }

    // ==================== 负责人：人工补签 ====================

    /**
     * 负责人为某报名者人工补签
     */
    @Transactional(rollbackFor = Exception.class)
    public void manualCheckin(Long signupId, String remark) {
        ActivitySignup signup = signupMapper.selectById(signupId);
        if (signup == null) {
            throw new BusinessException(ResultCode.SIGNUP_NOT_FOUND);
        }
        Activity activity = activityMapper.selectById(signup.getActivityId());
        if (activity == null) {
            throw new BusinessException(ResultCode.ACTIVITY_NOT_FOUND);
        }
        clubService.assertLeader(activity.getClubId());

        if (signup.getStatus() != SignupStatus.APPROVED) {
            throw new BusinessException(ResultCode.SIGNUP_STATUS_ERROR, "仅已通过的报名可以补签");
        }
        if (signup.getCheckinStatus() != null && signup.getCheckinStatus() == 1) {
            throw new BusinessException(ResultCode.CHECKIN_ALREADY, "该同学已完成签到");
        }

        saveCheckin(signup.getActivityId(), signupId, signup.getUserId(), 2, 2,
                remark == null || remark.isBlank() ? "负责人人工补签" : remark);
        signupMapper.markCheckedIn(signupId);
        log.info("人工补签 signupId={} activityId={}", signupId, signup.getActivityId());
        cacheService.evictStatsAfterCommit();
    }

    // ==================== 查询 ====================

    /**
     * 我的签到记录
     */
    public PageResult<CheckinVO> myCheckins(int current, int size) {
        Long userId = UserContext.getUserId();
        Page<ActivityCheckin> page = new Page<>(current, size);
        Page<ActivityCheckin> result = checkinMapper.selectPage(page,
                new LambdaQueryWrapper<ActivityCheckin>()
                        .eq(ActivityCheckin::getUserId, userId)
                        .orderByDesc(ActivityCheckin::getCheckinTime));
        return PageResult.of(toVOList(result.getRecords()), result.getTotal(),
                result.getCurrent(), result.getSize());
    }

    /**
     * 某活动的签到情况（负责人/管理员）
     */
    public PageResult<CheckinVO> activityCheckins(Long activityId, int current, int size) {
        Activity activity = activityMapper.selectById(activityId);
        if (activity == null) {
            throw new BusinessException(ResultCode.ACTIVITY_NOT_FOUND);
        }
        clubService.assertLeader(activity.getClubId());

        Page<ActivityCheckin> page = new Page<>(current, size);
        Page<ActivityCheckin> result = checkinMapper.selectPage(page,
                new LambdaQueryWrapper<ActivityCheckin>()
                        .eq(ActivityCheckin::getActivityId, activityId)
                        .orderByDesc(ActivityCheckin::getCheckinTime));
        return PageResult.of(toVOList(result.getRecords()), result.getTotal(),
                result.getCurrent(), result.getSize());
    }

    /**
     * 未签到名单（已通过报名但未签到）
     */
    public List<CheckinVO> uncheckedList(Long activityId) {
        Activity activity = activityMapper.selectById(activityId);
        if (activity == null) {
            throw new BusinessException(ResultCode.ACTIVITY_NOT_FOUND);
        }
        clubService.assertLeader(activity.getClubId());

        List<ActivitySignup> signups = signupMapper.selectList(new LambdaQueryWrapper<ActivitySignup>()
                .eq(ActivitySignup::getActivityId, activityId)
                .eq(ActivitySignup::getStatus, SignupStatus.APPROVED)
                .and(w -> w.isNull(ActivitySignup::getCheckinStatus)
                        .or().eq(ActivitySignup::getCheckinStatus, 0)));

        if (signups.isEmpty()) {
            return List.of();
        }
        Set<Long> userIds = signups.stream().map(ActivitySignup::getUserId).collect(Collectors.toSet());
        Map<Long, SysUser> userMap = userMapper.selectByIds(userIds).stream()
                .collect(Collectors.toMap(SysUser::getId, u -> u));

        List<CheckinVO> vos = new ArrayList<>(signups.size());
        for (ActivitySignup s : signups) {
            CheckinVO vo = new CheckinVO();
            vo.setActivityId(activityId);
            vo.setActivityTitle(activity.getTitle());
            vo.setUserId(s.getUserId());
            vo.setStatus(0);
            SysUser u = userMap.get(s.getUserId());
            if (u != null) {
                vo.setRealName(u.getRealName());
                vo.setStudentNo(u.getStudentNo());
            }
            vos.add(vo);
        }
        return vos;
    }

    /**
     * 当前登录用户在某活动的签到结果（用于学生端展示「已签到 + 签到时间」）
     */
    public CheckinCodeVO mySession(Long activityId) {
        Activity activity = activityMapper.selectById(activityId);
        if (activity == null) {
            throw new BusinessException(ResultCode.ACTIVITY_NOT_FOUND);
        }
        CheckinCodeVO vo = buildCodeVO(activity, false);
        Long userId = UserContext.getUserIdOrNull();
        if (userId != null) {
            ActivitySignup signup = signupMapper.selectApprovedSignup(activityId, userId);
            if (signup != null && signup.getCheckinStatus() != null && signup.getCheckinStatus() == 1) {
                ActivityCheckin c = checkinMapper.selectOne(new LambdaQueryWrapper<ActivityCheckin>()
                        .eq(ActivityCheckin::getActivityId, activityId)
                        .eq(ActivityCheckin::getUserId, userId)
                        .orderByAsc(ActivityCheckin::getCheckinTime)
                        .last("LIMIT 1"));
                if (c != null) {
                    vo.setMyCheckinTime(c.getCheckinTime());
                }
            }
        }
        return vo;
    }

    /**
     * 当前生效的二维码签到途径（与具体活动无关）
     * <p>学生端的「扫码签到」是通用入口，进页面时还不知道会扫到哪个活动，
     * 但界面要先按全局配置决定展示「上传图片识别」还是「调用摄像头扫码」，
     * 所以单独提供这个不依赖 activityId 的查询。</p>
     */
    public ScanModeVO scanMode() {
        String mode = QrScanMode.normalize(qrScanMode);
        ScanModeVO vo = new ScanModeVO();
        vo.setQrScanMode(mode);
        vo.setQrScanModeText(QrScanMode.text(mode));
        vo.setAllowImageScan(QrScanMode.allowImage(mode));
        vo.setAllowCameraScan(QrScanMode.allowCamera(mode));
        return vo;
    }

    // ==================== 内部方法 ====================

    private Activity requireLeaderActivity(Long activityId) {
        Activity activity = activityMapper.selectById(activityId);
        if (activity == null) {
            throw new BusinessException(ResultCode.ACTIVITY_NOT_FOUND);
        }
        clubService.assertLeader(activity.getClubId());
        return activity;
    }

    /**
     * 只有报名中/进行中的活动允许发起签到
     */
    private void assertCheckinable(Activity activity) {
        int status = activity.getStatus() == null ? -1 : activity.getStatus();
        if (status != ActivityStatus.SIGNUP_OPEN && status != ActivityStatus.ONGOING) {
            throw new BusinessException(ResultCode.ACTIVITY_STATUS_ERROR,
                    "活动当前状态为【" + ActivityStatus.text(activity.getStatus()) + "】，无法发起签到");
        }
    }

    /**
     * 组装签到会话视图
     *
     * @param forLeader 为 true 时返回签到码明文与二维码
     */
    private CheckinCodeVO buildCodeVO(Activity activity, boolean forLeader) {
        Long activityId = activity.getId();
        Integer mode = activity.getCheckinMode();
        LocalDateTime open = activity.getCheckinStartTime();
        LocalDateTime close = activity.getCheckinEndTime();
        LocalDateTime now = LocalDateTime.now().withNano(0);

        CheckinCodeVO vo = new CheckinCodeVO();
        vo.setActivityId(activityId);
        vo.setTitle(activity.getTitle());
        vo.setCheckinMode(mode);
        vo.setCheckinModeText(CheckinMode.text(mode));
        vo.setStartTime(open);
        vo.setEndTime(close);
        vo.setCheckedInCount(signupMapper.countCheckedIn(activityId));
        vo.setShouldCheckinCount(countApproved(activityId));

        vo.setNeedCode(mode != null && mode == CheckinMode.CODE);
        vo.setNeedScan(mode != null && mode == CheckinMode.QRCODE);

        // 扫码途径：仅二维码签到有意义，其他方式也带上便于前端统一处理
        String scanMode = QrScanMode.normalize(qrScanMode);
        vo.setQrScanMode(scanMode);
        vo.setQrScanModeText(QrScanMode.text(scanMode));
        vo.setAllowImageScan(QrScanMode.allowImage(scanMode));
        vo.setAllowCameraScan(QrScanMode.allowCamera(scanMode));

        if (mode == null || open == null || close == null) {
            vo.setActive(false);
            vo.setInWindow(false);
            vo.setWindowStatus("未发起");
            return vo;
        }

        vo.setOpenTime(open.format(DTF));
        vo.setCloseTime(close.format(DTF));
        if (now.isBefore(open)) {
            vo.setActive(false);
            vo.setInWindow(false);
            vo.setWindowStatus("未开始");
        } else if (!now.isBefore(close)) {
            vo.setActive(false);
            vo.setInWindow(false);
            vo.setWindowStatus("已结束");
        } else {
            vo.setActive(true);
            vo.setInWindow(true);
            vo.setWindowStatus("进行中");
        }

        // 签到码明文与二维码：仅负责人可见；二维码方式必须有码
        String code = activity.getCheckinCode();
        if (forLeader) {
            vo.setCode(code);
        }
        if (mode != null && mode == CheckinMode.QRCODE && code != null && !code.isBlank()) {
            String qrContent = String.format("{\"type\":\"club-checkin\",\"activityId\":%d,\"code\":\"%s\"}",
                    activityId, code);
            vo.setQrContent(qrContent);
            vo.setQrBase64(generateQrBase64(qrContent));
        }
        return vo;
    }

    /**
     * 识别签到二维码图片
     * <p>小程序/网页无法每次都调起摄像头（例如系统相册里已保存的二维码截图），
     * 因此提供「上传图片 → 后端解码」的途径。解码出 {@code club-checkin} JSON 后
     * 顺带把活动标题、签到方式、窗口状态回给前端，前端再调签到接口完成签到。</p>
     *
     * @param file 二维码图片（PNG/JPG 等）
     */
    public QrDecodeVO decodeQrImage(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ResultCode.FILE_EMPTY);
        }
        String raw = decodeRawText(file);
        if (raw == null || raw.isBlank()) {
            throw new BusinessException(ResultCode.CHECKIN_CODE_ERROR, "未能从图片中识别出二维码，请换一张更清晰的图片");
        }

        QrDecodeVO vo = new QrDecodeVO();
        vo.setRawContent(raw);
        vo.setValid(false);

        Long activityId = null;
        String code = null;
        String type = null;
        try {
            Map<?, ?> parsed = JSON_MAPPER.readValue(raw, Map.class);
            type = parsed.get("type") == null ? null : String.valueOf(parsed.get("type"));
            Object aid = parsed.get("activityId");
            if (aid != null) {
                activityId = Long.valueOf(String.valueOf(aid).trim());
            }
            Object c = parsed.get("code");
            code = c == null ? null : String.valueOf(c);
        } catch (Exception e) {
            // 不是本平台的签到二维码
            log.warn("二维码内容不是合法 JSON：{}", raw);
        }
        vo.setType(type);
        vo.setActivityId(activityId);
        vo.setCode(code);

        if (!"club-checkin".equals(type) || activityId == null || code == null || code.isBlank()) {
            throw new BusinessException(ResultCode.CHECKIN_CODE_ERROR, "这不是本平台的活动签到二维码");
        }

        Activity activity = activityMapper.selectById(activityId);
        if (activity == null) {
            throw new BusinessException(ResultCode.ACTIVITY_NOT_FOUND);
        }
        // 用与签到一致的规则校验码是否仍有效，避免上传旧图白跑一趟
        if (!code.equals(activity.getCheckinCode())) {
            throw new BusinessException(ResultCode.CHECKIN_CODE_ERROR, "该二维码已失效，请扫描负责人当前展示的二维码");
        }
        vo.setValid(true);
        vo.setActivityTitle(activity.getTitle());
        vo.setCheckinModeText(CheckinMode.text(activity.getCheckinMode()));
        vo.setWindowStatus(windowStatusOf(activity));
        return vo;
    }

    /**
     * 用 ZXing 从图片字节里解出文本，兼容手机拍摄的彩色/倾斜图片
     */
    private String decodeRawText(MultipartFile file) {
        try (InputStream in = file.getInputStream()) {
            BufferedImage image = ImageIO.read(in);
            if (image == null) {
                throw new BusinessException(ResultCode.FILE_TYPE_ERROR, "图片格式不支持，请上传 PNG/JPG 图片");
            }
            Map<DecodeHintType, Object> hints = new EnumMap<>(DecodeHintType.class);
            hints.put(DecodeHintType.CHARACTER_SET, "UTF-8");
            hints.put(DecodeHintType.TRY_HARDER, Boolean.TRUE);
            hints.put(DecodeHintType.POSSIBLE_FORMATS, List.of(BarcodeFormat.QR_CODE));
            MultiFormatReader reader = new MultiFormatReader();
            reader.setHints(hints);
            try {
                return reader.decode(new BinaryBitmap(new HybridBinarizer(new BufferedImageLuminanceSource(image)))).getText();
            } catch (NotFoundException e) {
                // 整图识别失败时，再用「先缩放 2 倍」兜底，照顾截图周围留白过多的情况
                return decodeScaled(image, hints);
            }
        } catch (IOException e) {
            log.error("读取二维码图片失败", e);
            throw new BusinessException(ResultCode.ERROR, "读取图片失败，请重试");
        }
    }

    private String decodeScaled(BufferedImage source, Map<DecodeHintType, Object> hints) {
        try {
            BufferedImage scaled = new BufferedImage(source.getWidth() * 2, source.getHeight() * 2, BufferedImage.TYPE_INT_RGB);
            var g = scaled.createGraphics();
            g.drawImage(source, 0, 0, scaled.getWidth(), scaled.getHeight(), null);
            g.dispose();
            MultiFormatReader reader = new MultiFormatReader();
            reader.setHints(hints);
            return reader.decode(new BinaryBitmap(new HybridBinarizer(new BufferedImageLuminanceSource(scaled)))).getText();
        } catch (NotFoundException e) {
            throw new BusinessException(ResultCode.CHECKIN_CODE_ERROR, "未能从图片中识别出二维码，请换一张更清晰的图片");
        }
    }

    /**
     * 签到会话的窗口状态文案
     */
    private String windowStatusOf(Activity activity) {
        Integer mode = activity.getCheckinMode();
        LocalDateTime open = activity.getCheckinStartTime();
        LocalDateTime close = activity.getCheckinEndTime();
        if (mode == null || open == null || close == null) {
            return "未发起";
        }
        LocalDateTime now = LocalDateTime.now().withNano(0);
        if (now.isBefore(open)) {
            return "未开始";
        }
        return now.isBefore(close) ? "进行中" : "已结束";
    }

    /**
     * 生成二维码 Base64
     */
    private String generateQrBase64(String content) {
        try {
            Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
            hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
            hints.put(EncodeHintType.MARGIN, 1);
            BitMatrix matrix = new MultiFormatWriter()
                    .encode(content, BarcodeFormat.QR_CODE, 400, 400, hints);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matrix, "PNG", out);
            return "data:image/png;base64," + Base64.getEncoder().encodeToString(out.toByteArray());
        } catch (Exception e) {
            log.error("生成签到二维码失败", e);
            throw new BusinessException(ResultCode.ERROR, "生成签到二维码失败");
        }
    }

    private int countApproved(Long activityId) {
        return Math.toIntExact(signupMapper.selectCount(new LambdaQueryWrapper<ActivitySignup>()
                .eq(ActivitySignup::getActivityId, activityId)
                .eq(ActivitySignup::getStatus, SignupStatus.APPROVED)));
    }

    private List<CheckinVO> toVOList(List<ActivityCheckin> checkins) {
        if (checkins == null || checkins.isEmpty()) {
            return List.of();
        }
        Set<Long> activityIds = checkins.stream().map(ActivityCheckin::getActivityId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Set<Long> userIds = checkins.stream().map(ActivityCheckin::getUserId)
                .filter(Objects::nonNull).collect(Collectors.toSet());

        Map<Long, Activity> activityMap = activityIds.isEmpty() ? Map.of()
                : activityMapper.selectByIds(activityIds).stream()
                .collect(Collectors.toMap(Activity::getId, a -> a));
        Map<Long, SysUser> userMap = userIds.isEmpty() ? Map.of()
                : userMapper.selectByIds(userIds).stream()
                .collect(Collectors.toMap(SysUser::getId, u -> u));

        List<CheckinVO> vos = new ArrayList<>(checkins.size());
        for (ActivityCheckin c : checkins) {
            vos.add(toCheckinVO(c, activityMap.get(c.getActivityId()), userMap.get(c.getUserId())));
        }
        return vos;
    }

    private CheckinVO toCheckinVO(ActivityCheckin c, Activity a, SysUser u) {
        CheckinVO vo = new CheckinVO();
        vo.setId(c.getId());
        vo.setActivityId(c.getActivityId());
        vo.setUserId(c.getUserId());
        vo.setCheckinTime(c.getCheckinTime());
        vo.setCheckinType(c.getCheckinType());
        vo.setCheckinTypeText(checkinTypeText(c.getCheckinType()));
        vo.setStatus(c.getStatus());
        vo.setRemark(c.getRemark());
        if (a != null) {
            vo.setActivityTitle(a.getTitle());
        }
        if (u != null) {
            vo.setRealName(u.getRealName());
            vo.setStudentNo(u.getStudentNo());
        }
        return vo;
    }

    /**
     * 签到记录类型文案：1二维码 2人工补签 3无条件 4签到码
     */
    public static String checkinTypeText(Integer type) {
        if (type == null) {
            return "未知";
        }
        return switch (type) {
            case 1 -> "扫码签到";
            case 2 -> "人工补签";
            case 3 -> "无条件签到";
            case 4 -> "签到码签到";
            default -> "未知";
        };
    }
}
