package com.club.platform.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.club.platform.common.BusinessException;
import com.club.platform.common.PageResult;
import com.club.platform.common.ResultCode;
import com.club.platform.constant.ActivityStatus;
import com.club.platform.constant.CheckinMode;
import com.club.platform.constant.NoticeBizType;
import com.club.platform.constant.NoticeCategory;
import com.club.platform.constant.NoticeLinkType;
import com.club.platform.constant.RoleCode;
import com.club.platform.constant.SignupStatus;
import com.club.platform.dto.SignupAuditDTO;
import com.club.platform.dto.SignupQueryDTO;
import com.club.platform.entity.*;
import com.club.platform.mapper.*;
import com.club.platform.security.LoginUser;
import com.club.platform.security.UserContext;
import com.club.platform.vo.SignupResultVO;
import com.club.platform.vo.SignupVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 报名服务
 * <p><b>核心：名额安全的实现</b></p>
 * <ol>
 *   <li>数据库唯一索引 uk_signup_activity_user(activity_id, user_id) 防止同一用户重复报名；</li>
 *   <li>{@code UPDATE activity SET enrolled_count = enrolled_count + 1 WHERE id = ? AND enrolled_count < capacity}
 *       条件原子更新抢占名额，依赖 InnoDB 行锁，affected = 0 即代表名额已满，不做"先查后改"；</li>
 *   <li>名额满后进入候补队列（waitlist_no 递增），有人取消时在事务内
 *       {@code SELECT ... FOR UPDATE} 锁住活动行后把队首转正。</li>
 * </ol>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SignupService {

    private final ActivityMapper activityMapper;
    private final ActivitySignupMapper signupMapper;
    private final ActivityCheckinMapper checkinMapper;
    private final CacheService cacheService;
    private final ActivityCommentMapper commentMapper;
    private final SysUserMapper userMapper;
    private final ClubService clubService;
    private final NotificationService notificationService;

    @Value("${club.signup.waitlist-enabled:true}")
    private boolean waitlistEnabled;

    // ==================== 报名 ====================

    /**
     * 活动报名
     */
    @Transactional(rollbackFor = Exception.class)
    public SignupResultVO signup(Long activityId) {
        Long userId = UserContext.getUserId();

        Activity activity = activityMapper.selectById(activityId);
        if (activity == null) {
            throw new BusinessException(ResultCode.ACTIVITY_NOT_FOUND);
        }

        // 1. 状态校验
        if (activity.getStatus() != ActivityStatus.SIGNUP_OPEN) {
            throw new BusinessException(ResultCode.ACTIVITY_STATUS_ERROR,
                    "活动当前状态为【" + ActivityStatus.text(activity.getStatus()) + "】，暂不可报名");
        }

        // 2. 时间窗校验
        LocalDateTime now = LocalDateTime.now();
        if (activity.getSignupStartTime() != null && now.isBefore(activity.getSignupStartTime())) {
            throw new BusinessException(ResultCode.ACTIVITY_SIGNUP_CLOSED, "报名尚未开始");
        }
        if (activity.getSignupEndTime() != null && now.isAfter(activity.getSignupEndTime())) {
            throw new BusinessException(ResultCode.ACTIVITY_SIGNUP_CLOSED, "报名已截止");
        }

        // 3. 重复报名校验
        ActivitySignup exist = signupMapper.selectActiveSignup(activityId, userId);
        if (exist != null) {
            throw new BusinessException(ResultCode.ACTIVITY_ALREADY_SIGNUP);
        }

        boolean needAudit = activity.getNeedAudit() != null && activity.getNeedAudit() == 1;

        // 4. 条件原子更新抢占名额（核心）
        int affected = activityMapper.tryEnroll(activityId, activity.getCapacity());
        if (affected > 0) {
            // 抢到名额
            try {
                ActivitySignup signup = buildSignup(activityId, userId,
                        needAudit ? SignupStatus.PENDING : SignupStatus.APPROVED, 0);
                signupMapper.insert(signup);
            } catch (DuplicateKeyException e) {
                // 唯一索引兜底：并发重复提交同一用户，回滚名额
                log.warn("重复报名被唯一索引拦截 activityId={} userId={}", activityId, userId);
                throw new BusinessException(ResultCode.ACTIVITY_ALREADY_SIGNUP);
            }
            log.info("报名成功 activityId={} userId={} 类型={}", activityId, userId, needAudit ? "待审核" : "直接通过");
            // 埋点：需要审核时通知活动负责人（失败不影响报名）
            if (needAudit) {
                SysUser student = userMapper.selectById(userId);
                String studentName = student == null || !StringUtils.hasText(student.getRealName())
                        ? "某位同学" : student.getRealName();
                notificationService.pushActivityLeader(activity.getLeaderId(), activity.getClubId(),
                        NoticeCategory.ACTIVITY, NoticeBizType.SIGNUP_SUBMIT, "新的报名待审核",
                        studentName + " 报名了活动《" + activity.getTitle() + "》，请及时审核",
                        NoticeLinkType.SIGNUP_AUDIT, activityId);
            }
            cacheService.evictStatsAfterCommit();
            return needAudit ? SignupResultVO.pending() : SignupResultVO.approved();
        }

        // 5. 名额已满 → 候补
        if (!waitlistEnabled) {
            throw new BusinessException(ResultCode.ACTIVITY_FULL);
        }
        int waitlistNo = signupMapper.nextWaitlistNo(activityId);
        try {
            ActivitySignup signup = buildSignup(activityId, userId, SignupStatus.WAITLIST, waitlistNo);
            signupMapper.insert(signup);
            activityMapper.incrWaitlist(activityId);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ResultCode.ACTIVITY_ALREADY_SIGNUP);
        }
        log.info("进入候补 activityId={} userId={} 序号={}", activityId, userId, waitlistNo);
        cacheService.evictStatsAfterCommit();
        return SignupResultVO.waitlist(waitlistNo);
    }

    /**
     * 取消报名，并自动把候补队首转正
     */
    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long signupId) {
        ActivitySignup signup = signupMapper.selectById(signupId);
        if (signup == null) {
            throw new BusinessException(ResultCode.SIGNUP_NOT_FOUND);
        }
        Long userId = UserContext.getUserId();
        if (!Objects.equals(signup.getUserId(), userId) && !UserContext.isAdmin()) {
            throw new BusinessException(ResultCode.NOT_SIGNUP_USER);
        }
        if (signup.getStatus() == SignupStatus.CANCELLED) {
            throw new BusinessException(ResultCode.SIGNUP_STATUS_ERROR, "该报名已取消");
        }
        if (signup.getStatus() == SignupStatus.REJECTED) {
            throw new BusinessException(ResultCode.SIGNUP_STATUS_ERROR, "已拒绝的报名无需取消");
        }

        Long activityId = signup.getActivityId();
        Activity activity = activityMapper.selectById(activityId);
        if (activity != null && activity.getStatus() == ActivityStatus.FINISHED) {
            throw new BusinessException(ResultCode.ACTIVITY_STATUS_ERROR, "活动已结束，无法取消报名");
        }

        int wasApproved = signup.getStatus() == SignupStatus.APPROVED ? 1 : 0;
        int wasWaitlist = signup.getStatus() == SignupStatus.WAITLIST ? 1 : 0;

        // 1. 更新本条报名为已取消
        ActivitySignup update = new ActivitySignup();
        update.setId(signupId);
        update.setStatus(SignupStatus.CANCELLED);
        update.setCancelTime(LocalDateTime.now());
        update.setWaitlistNo(0);
        signupMapper.updateById(update);

        // 2. 释放计数
        if (wasApproved == 1) {
            activityMapper.releaseSlot(activityId);
        } else if (wasWaitlist == 1) {
            activityMapper.decrWaitlist(activityId);
        }

        // 3. 候补转正（只有原本占用了名额的情况才需要转正）
        if (wasApproved == 1) {
            promoteFirstWaitlist(activityId);
        }
        cacheService.evictStatsAfterCommit();
    }

    /**
     * 候补队首转正：锁活动行后取队首并转正
     * <p>必须在事务内调用。</p>
     */
    private void promoteFirstWaitlist(Long activityId) {
        // 悲观锁：防止并发取消时同一候补者被重复转正
        activityMapper.selectByIdForUpdate(activityId);

        ActivitySignup first = signupMapper.selectFirstWaitlist(activityId);
        if (first == null) {
            return;
        }
        int promoted = signupMapper.promoteWaitlist(first.getId());
        if (promoted > 0) {
            activityMapper.tryEnroll(activityId, Integer.MAX_VALUE);
            activityMapper.decrWaitlist(activityId);
            log.info("候补转正 activityId={} userId={} signupId={}", activityId, first.getUserId(), first.getId());
        }
    }

    // ==================== 查询 ====================

    /**
     * 我的报名列表
     */
    public PageResult<SignupVO> mySignups(SignupQueryDTO query) {
        Long userId = UserContext.getUserId();
        Page<ActivitySignup> page = new Page<>(query.getCurrent(), query.getSize());

        LambdaQueryWrapper<ActivitySignup> wrapper = new LambdaQueryWrapper<ActivitySignup>()
                .eq(ActivitySignup::getUserId, userId)
                .eq(query.getStatus() != null, ActivitySignup::getStatus, query.getStatus())
                .eq(query.getActivityId() != null, ActivitySignup::getActivityId, query.getActivityId())
                .orderByDesc(ActivitySignup::getSignupTime);

        Page<ActivitySignup> result = signupMapper.selectPage(page, wrapper);
        List<SignupVO> vos = toVOList(result.getRecords(), true);
        return PageResult.of(vos, result.getTotal(), result.getCurrent(), result.getSize());
    }

    /**
     * 某活动的报名名单（负责人/管理员）
     */
    public PageResult<SignupVO> activitySignups(Long activityId, SignupQueryDTO query) {
        Activity activity = activityMapper.selectById(activityId);
        if (activity == null) {
            throw new BusinessException(ResultCode.ACTIVITY_NOT_FOUND);
        }
        clubService.assertLeader(activity.getClubId());

        LambdaQueryWrapper<ActivitySignup> wrapper = new LambdaQueryWrapper<ActivitySignup>()
                .eq(ActivitySignup::getActivityId, activityId)
                .eq(query.getStatus() != null, ActivitySignup::getStatus, query.getStatus())
                .ne(query.getStatus() == null, ActivitySignup::getStatus, SignupStatus.CANCELLED)
                .orderByAsc(ActivitySignup::getWaitlistNo)
                .orderByAsc(ActivitySignup::getSignupTime);

        // 关键词搜索姓名/学号：先查用户ID再过滤
        if (StringUtils.hasText(query.getKeyword())) {
            List<Long> userIds = userMapper.selectList(new LambdaQueryWrapper<SysUser>()
                            .select(SysUser::getId)
                            .and(w -> w.like(SysUser::getRealName, query.getKeyword())
                                    .or().like(SysUser::getStudentNo, query.getKeyword())
                                    .or().like(SysUser::getUsername, query.getKeyword())))
                    .stream().map(SysUser::getId).collect(Collectors.toList());
            if (userIds.isEmpty()) {
                return PageResult.empty(query.getCurrent(), query.getSize());
            }
            wrapper.in(ActivitySignup::getUserId, userIds);
        }

        Page<ActivitySignup> page = new Page<>(query.getCurrent(), query.getSize());
        Page<ActivitySignup> result = signupMapper.selectPage(page, wrapper);
        List<SignupVO> vos = toVOList(result.getRecords(), false);
        return PageResult.of(vos, result.getTotal(), result.getCurrent(), result.getSize());
    }

    /**
     * 负责人审核报名
     */
    @Transactional(rollbackFor = Exception.class)
    public void auditSignup(Long signupId, SignupAuditDTO dto) {
        ActivitySignup signup = signupMapper.selectById(signupId);
        if (signup == null) {
            throw new BusinessException(ResultCode.SIGNUP_NOT_FOUND);
        }
        Activity activity = activityMapper.selectById(signup.getActivityId());
        if (activity == null) {
            throw new BusinessException(ResultCode.ACTIVITY_NOT_FOUND);
        }
        clubService.assertLeader(activity.getClubId());

        if (signup.getStatus() != SignupStatus.PENDING) {
            throw new BusinessException(ResultCode.SIGNUP_STATUS_ERROR, "仅待审核的报名可以审核");
        }

        ActivitySignup update = new ActivitySignup();
        update.setId(signupId);
        update.setAuditTime(LocalDateTime.now());
        update.setRemark(dto.getRemark());

        if (dto.getResult() == 1) {
            // 通过：占用名额已在报名时预扣，此处无需再抢
            update.setStatus(SignupStatus.APPROVED);
            signupMapper.updateById(update);
        } else {
            // 拒绝：释放预扣的名额，并尝试把候补队首转正
            update.setStatus(SignupStatus.REJECTED);
            signupMapper.updateById(update);
            activityMapper.releaseSlot(signup.getActivityId());
            promoteFirstWaitlist(signup.getActivityId());
        }

        // 埋点：通知报名学生（失败不影响审核）
        boolean approved = dto.getResult() == 1;
        String title = approved ? "报名审核通过" : "报名未通过";
        String content = approved
                ? "你报名的活动《" + activity.getTitle() + "》已通过审核"
                : "你报名的活动《" + activity.getTitle() + "》未通过"
                + (StringUtils.hasText(dto.getRemark()) ? "：" + dto.getRemark() : "");
        notificationService.push(signup.getUserId(), NoticeCategory.ACTIVITY,
                NoticeBizType.SIGNUP_RESULT, title, content,
                NoticeLinkType.SIGNUP_RESULT, activity.getId());

        cacheService.evictStatsAfterCommit();
    }

    /**
     * 负责人移除报名（踢人）
     */
    @Transactional(rollbackFor = Exception.class)
    public void removeSignup(Long signupId) {
        ActivitySignup signup = signupMapper.selectById(signupId);
        if (signup == null) {
            throw new BusinessException(ResultCode.SIGNUP_NOT_FOUND);
        }
        Activity activity = activityMapper.selectById(signup.getActivityId());
        if (activity == null) {
            throw new BusinessException(ResultCode.ACTIVITY_NOT_FOUND);
        }
        clubService.assertLeader(activity.getClubId());

        int wasApproved = signup.getStatus() == SignupStatus.APPROVED ? 1 : 0;
        int wasWaitlist = signup.getStatus() == SignupStatus.WAITLIST ? 1 : 0;

        signupMapper.deleteById(signupId);

        if (wasApproved == 1) {
            activityMapper.releaseSlot(signup.getActivityId());
            promoteFirstWaitlist(signup.getActivityId());
        } else if (wasWaitlist == 1) {
            activityMapper.decrWaitlist(signup.getActivityId());
        }
        cacheService.evictStatsAfterCommit();
    }

    /**
     * 查询我在某活动的报名记录
     */
    public SignupVO mySignupOf(Long activityId) {
        Long userId = UserContext.getUserId();
        ActivitySignup signup = signupMapper.selectOne(new LambdaQueryWrapper<ActivitySignup>()
                .eq(ActivitySignup::getActivityId, activityId)
                .eq(ActivitySignup::getUserId, userId)
                .orderByDesc(ActivitySignup::getSignupTime)
                .last("LIMIT 1"));
        if (signup == null) {
            return null;
        }
        List<SignupVO> vos = toVOList(List.of(signup), true);
        return vos.isEmpty() ? null : vos.get(0);
    }

    // ==================== 内部方法 ====================

    private ActivitySignup buildSignup(Long activityId, Long userId, int status, int waitlistNo) {
        ActivitySignup signup = new ActivitySignup();
        signup.setActivityId(activityId);
        signup.setUserId(userId);
        signup.setStatus(status);
        signup.setWaitlistNo(waitlistNo);
        signup.setCheckinStatus(0);
        signup.setSignupTime(LocalDateTime.now());
        if (status == SignupStatus.APPROVED) {
            signup.setAuditTime(LocalDateTime.now());
        }
        return signup;
    }

    /**
     * 批量转 VO
     */
    private List<SignupVO> toVOList(List<ActivitySignup> signups, boolean withActivity) {
        if (signups == null || signups.isEmpty()) {
            return List.of();
        }
        Set<Long> activityIds = signups.stream().map(ActivitySignup::getActivityId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Set<Long> userIds = signups.stream().map(ActivitySignup::getUserId)
                .filter(Objects::nonNull).collect(Collectors.toSet());

        Map<Long, Activity> activityMap = activityIds.isEmpty() ? Map.of()
                : activityMapper.selectByIds(activityIds).stream()
                .collect(Collectors.toMap(Activity::getId, a -> a));
        Map<Long, SysUser> userMap = userIds.isEmpty() ? Map.of()
                : userMapper.selectByIds(userIds).stream()
                .collect(Collectors.toMap(SysUser::getId, u -> u));

        // 已评价的活动集合
        Long currentUserId = UserContext.getUserIdOrNull();
        Set<Long> commentedIds = new HashSet<>();
        if (currentUserId != null && !activityIds.isEmpty()) {
            commentMapper.selectList(new LambdaQueryWrapper<ActivityComment>()
                            .select(ActivityComment::getActivityId)
                            .eq(ActivityComment::getUserId, currentUserId)
                            .in(ActivityComment::getActivityId, activityIds))
                    .forEach(c -> commentedIds.add(c.getActivityId()));
        }

        // 我的签到时间（批量，避免 N+1）
        Map<Long, LocalDateTime> myCheckinTimeMap = new HashMap<>();
        if (currentUserId != null && !activityIds.isEmpty()) {
            checkinMapper.selectList(new LambdaQueryWrapper<ActivityCheckin>()
                            .select(ActivityCheckin::getActivityId, ActivityCheckin::getCheckinTime)
                            .eq(ActivityCheckin::getUserId, currentUserId)
                            .in(ActivityCheckin::getActivityId, activityIds))
                    .forEach(c -> myCheckinTimeMap.merge(c.getActivityId(), c.getCheckinTime(),
                            (a1, a2) -> a1.isBefore(a2) ? a1 : a2));
        }

        List<SignupVO> vos = new ArrayList<>(signups.size());
        for (ActivitySignup s : signups) {
            SignupVO vo = new SignupVO();
            vo.setId(s.getId());
            vo.setActivityId(s.getActivityId());
            vo.setUserId(s.getUserId());
            vo.setStatus(s.getStatus());
            vo.setStatusText(SignupStatus.text(s.getStatus()));
            vo.setWaitlistNo(s.getWaitlistNo());
            vo.setCheckinStatus(s.getCheckinStatus());
            vo.setSignupTime(s.getSignupTime());
            vo.setAuditTime(s.getAuditTime());
            vo.setCancelTime(s.getCancelTime());
            vo.setRemark(s.getRemark());

            Activity a = activityMap.get(s.getActivityId());
            if (a != null) {
                vo.setActivityTitle(a.getTitle());
                vo.setActivityCover(a.getCover());
                vo.setActivityLocation(a.getLocation());
                vo.setActivityStartTime(a.getStartTime());
                vo.setActivityEndTime(a.getEndTime());
                vo.setActivityStatus(a.getStatus());
                vo.setActivityStatusText(ActivityStatus.text(a.getStatus()));

                LocalDateTime now = LocalDateTime.now();
                boolean approved = s.getStatus() == SignupStatus.APPROVED;
                // 可取消：未结束且未取消
                vo.setCanCancel(!approved || a.getStatus() != ActivityStatus.FINISHED
                        ? s.getStatus() == SignupStatus.APPROVED
                        || s.getStatus() == SignupStatus.PENDING
                        || s.getStatus() == SignupStatus.WAITLIST
                        : false);

                // 签到会话信息
                Integer mode = a.getCheckinMode();
                vo.setCheckinMode(mode);
                vo.setCheckinModeText(CheckinMode.text(mode));
                boolean inWindow = isCheckinInWindow(a, now);
                vo.setCheckinWindowStatus(checkinWindowStatus(a, now));
                vo.setCheckinTime(myCheckinTimeMap.get(a.getId()));
                // 可签到：已通过、未签到、负责人已发起签到且处于签到窗口内
                vo.setCanCheckin(approved && (s.getCheckinStatus() == null || s.getCheckinStatus() == 0)
                        && inWindow && a.getStatus() != ActivityStatus.FINISHED);
                // 可评价：已签到且活动已结束
                boolean commented = commentedIds.contains(s.getActivityId());
                vo.setCommented(commented);
                vo.setCanComment(approved && s.getCheckinStatus() != null && s.getCheckinStatus() == 1
                        && a.getStatus() == ActivityStatus.FINISHED && !commented);
            }

            SysUser u = userMap.get(s.getUserId());
            if (u != null) {
                vo.setRealName(u.getRealName());
                vo.setUsername(u.getUsername());
                vo.setStudentNo(u.getStudentNo());
                vo.setCollege(u.getCollege());
                vo.setMajor(u.getMajor());
                vo.setClassName(u.getClassName());
                vo.setPhone(u.getPhone());
            }
            vos.add(vo);
        }
        return vos;
    }

    /**
     * 活动当前是否处于签到窗口内
     */
    private boolean isCheckinInWindow(Activity a, LocalDateTime now) {
        if (a.getCheckinMode() == null || a.getCheckinStartTime() == null || a.getCheckinEndTime() == null) {
            return false;
        }
        return !now.isBefore(a.getCheckinStartTime()) && now.isBefore(a.getCheckinEndTime());
    }

    /**
     * 签到窗口状态文案
     */
    private String checkinWindowStatus(Activity a, LocalDateTime now) {
        if (a.getCheckinMode() == null || a.getCheckinStartTime() == null || a.getCheckinEndTime() == null) {
            return "未发起";
        }
        if (now.isBefore(a.getCheckinStartTime())) {
            return "未开始";
        }
        if (!now.isBefore(a.getCheckinEndTime())) {
            return "已结束";
        }
        return "进行中";
    }

    /**
     * 导出报名名单为 Excel（EasyExcel 由 Controller 层调用时使用）
     */
    public List<SignupVO> exportList(Long activityId) {
        Activity activity = activityMapper.selectById(activityId);
        if (activity == null) {
            throw new BusinessException(ResultCode.ACTIVITY_NOT_FOUND);
        }
        clubService.assertLeader(activity.getClubId());

        List<ActivitySignup> signups = signupMapper.selectList(new LambdaQueryWrapper<ActivitySignup>()
                .eq(ActivitySignup::getActivityId, activityId)
                .ne(ActivitySignup::getStatus, SignupStatus.CANCELLED)
                .orderByAsc(ActivitySignup::getWaitlistNo)
                .orderByAsc(ActivitySignup::getSignupTime));
        return toVOList(signups, false);
    }
}
