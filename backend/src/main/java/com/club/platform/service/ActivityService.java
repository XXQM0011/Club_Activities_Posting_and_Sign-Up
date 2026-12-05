package com.club.platform.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.club.platform.common.BusinessException;
import com.club.platform.common.PageResult;
import com.club.platform.common.ResultCode;
import com.club.platform.constant.ActivityStatus;
import com.club.platform.constant.CacheKeys;
import com.club.platform.constant.CheckinMode;
import com.club.platform.constant.NoticeBizType;
import com.club.platform.constant.NoticeCategory;
import com.club.platform.constant.NoticeLinkType;
import com.club.platform.constant.RoleCode;
import com.club.platform.constant.SignupStatus;
import com.club.platform.dto.*;
import com.club.platform.entity.*;
import com.club.platform.mapper.*;
import com.club.platform.security.LoginUser;
import com.club.platform.security.UserContext;
import com.club.platform.vo.ActivityDetailVO;
import com.club.platform.vo.ActivityVO;
import com.club.platform.vo.BatchDeleteResultVO;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 活动服务：CRUD、提交审核、审核、状态流转
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ActivityService {

    private final ActivityMapper activityMapper;
    private final ActivityCategoryMapper categoryMapper;
    private final ClubMapper clubMapper;
    private final SysUserMapper userMapper;
    private final ActivitySignupMapper signupMapper;
    private final ActivityCheckinMapper checkinMapper;
    private final ActivityCommentMapper commentMapper;
    private final CacheService cacheService;
    private final ClubService clubService;
    /** 用于活动分类等读缓存的序列化（Spring Boot 已按 JacksonConfig 配置好） */
    private final ObjectMapper objectMapper;
    private final NotificationService notificationService;

    // ==================== 活动分类 ====================

    /**
     * 活动分类列表
     * <p>首页、发布页、筛选条都会调，但分类几乎不变。走 Redis 缓存（10 分钟），
     * 新增/修改/删除分类时主动清除；Redis 不可用时自动回落数据库查询。</p>
     */
    public List<ActivityCategory> listCategories() {
        String cached = cacheService.getJson(CacheKeys.ACTIVITY_CATEGORY);
        if (cached != null) {
            try {
                return objectMapper.readValue(cached, new TypeReference<List<ActivityCategory>>() {
                });
            } catch (Exception e) {
                log.debug("活动分类缓存反序列化失败，回落数据库：{}", e.getMessage());
            }
        }
        List<ActivityCategory> list = categoryMapper.selectList(new LambdaQueryWrapper<ActivityCategory>()
                .eq(ActivityCategory::getStatus, 1)
                .orderByAsc(ActivityCategory::getSort));
        try {
            cacheService.setJson(CacheKeys.ACTIVITY_CATEGORY,
                    objectMapper.writeValueAsString(list), CacheKeys.CATEGORY_TTL_SECONDS);
        } catch (Exception e) {
            log.debug("活动分类缓存写入失败：{}", e.getMessage());
        }
        return list;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long saveCategory(CategorySaveDTO dto) {
        Long exists = categoryMapper.selectCount(new LambdaQueryWrapper<ActivityCategory>()
                .eq(ActivityCategory::getName, dto.getName())
                .ne(dto.getId() != null, ActivityCategory::getId, dto.getId()));
        if (exists != null && exists > 0) {
            throw new BusinessException("分类名称已存在");
        }
        ActivityCategory entity = new ActivityCategory();
        entity.setId(dto.getId());
        entity.setName(dto.getName());
        entity.setIcon(dto.getIcon());
        entity.setSort(dto.getSort() == null ? 0 : dto.getSort());
        entity.setStatus(dto.getStatus() == null ? 1 : dto.getStatus());
        if (dto.getId() == null) {
            categoryMapper.insert(entity);
        } else {
            categoryMapper.updateById(entity);
        }
        // 分类变了，让缓存立即失效，避免最长 10 分钟的前端显示滞后
        cacheService.delete(CacheKeys.ACTIVITY_CATEGORY);
        return entity.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteCategory(Long id) {
        Long using = activityMapper.selectCount(new LambdaQueryWrapper<Activity>()
                .eq(Activity::getCategoryId, id));
        if (using != null && using > 0) {
            throw new BusinessException(ResultCode.CATEGORY_IN_USE, "该分类下还有活动，无法删除");
        }
        categoryMapper.deleteById(id);
        cacheService.delete(CacheKeys.ACTIVITY_CATEGORY);
    }

    // ==================== 活动查询 ====================

    /**
     * 分页查询活动（学生端只看到已发布状态，管理端可看全部）
     */
    public PageResult<ActivityVO> page(ActivityQueryDTO query) {
        LoginUser user = UserContext.get();
        boolean isAdmin = user != null && user.hasRole(RoleCode.ADMIN);

        LambdaQueryWrapper<Activity> wrapper = new LambdaQueryWrapper<>();

        // 非管理员：只能看已发布的（报名中/进行中/已结束）
        if (!isAdmin && (query.getMine() == null || !query.getMine())) {
            if (query.getStatus() != null) {
                wrapper.eq(Activity::getStatus, query.getStatus());
            } else if (StringUtils.hasText(query.getStatuses())) {
                List<Integer> statuses = Arrays.stream(query.getStatuses().split(","))
                        .filter(StringUtils::hasText).map(String::trim).map(Integer::valueOf)
                        .collect(Collectors.toList());
                wrapper.in(Activity::getStatus, statuses);
            } else {
                wrapper.in(Activity::getStatus,
                        ActivityStatus.SIGNUP_OPEN, ActivityStatus.ONGOING, ActivityStatus.FINISHED);
            }
        } else {
            if (query.getStatus() != null) {
                wrapper.eq(Activity::getStatus, query.getStatus());
            } else if (StringUtils.hasText(query.getStatuses())) {
                List<Integer> statuses = Arrays.stream(query.getStatuses().split(","))
                        .filter(StringUtils::hasText).map(String::trim).map(Integer::valueOf)
                        .collect(Collectors.toList());
                wrapper.in(Activity::getStatus, statuses);
            }
        }

        // 只看我负责的社团（负责人工作台）
        if (Boolean.TRUE.equals(query.getMine())) {
            if (user == null || user.getUserId() == null) {
                throw new BusinessException(ResultCode.UNAUTHORIZED);
            }
            List<Long> clubIds = clubService.leaderClubIds(user.getUserId());
            if (clubIds.isEmpty() && !isAdmin) {
                return PageResult.empty(query.getCurrent(), query.getSize());
            }
            if (!clubIds.isEmpty()) {
                wrapper.in(Activity::getClubId, clubIds);
            }
        }

        // 只看我报名的活动
        if (Boolean.TRUE.equals(query.getJoined())) {
            if (user == null || user.getUserId() == null) {
                throw new BusinessException(ResultCode.UNAUTHORIZED);
            }
            List<Long> activityIds = signupMapper.selectList(new LambdaQueryWrapper<ActivitySignup>()
                            .select(ActivitySignup::getActivityId)
                            .eq(ActivitySignup::getUserId, user.getUserId())
                            .in(ActivitySignup::getStatus,
                                    SignupStatus.PENDING, SignupStatus.APPROVED,
                                    SignupStatus.WAITLIST, SignupStatus.CANCELLED))
                    .stream().map(ActivitySignup::getActivityId).distinct().collect(Collectors.toList());
            if (activityIds.isEmpty()) {
                return PageResult.empty(query.getCurrent(), query.getSize());
            }
            wrapper.in(Activity::getId, activityIds);
        }

        wrapper.eq(query.getCategoryId() != null, Activity::getCategoryId, query.getCategoryId())
                .eq(query.getClubId() != null, Activity::getClubId, query.getClubId())
                .ge(query.getStartDate() != null, Activity::getStartTime, query.getStartDate())
                .le(query.getEndDate() != null, Activity::getStartTime, query.getEndDate())
                .and(StringUtils.hasText(query.getKeyword()), w -> w
                        .like(Activity::getTitle, query.getKeyword())
                        .or().like(Activity::getSummary, query.getKeyword())
                        .or().like(Activity::getLocation, query.getKeyword()));

        // 排序
        boolean asc = "asc".equalsIgnoreCase(query.getSortOrder());
        switch (query.getSortBy() == null ? "createTime" : query.getSortBy()) {
            case "startTime" -> wrapper.orderBy(true, asc, Activity::getStartTime);
            case "enrolledCount" -> wrapper.orderBy(true, asc, Activity::getEnrolledCount);
            default -> wrapper.orderBy(true, asc, Activity::getCreateTime);
        }

        Page<Activity> page = new Page<>(query.getCurrent(), query.getSize());
        Page<Activity> result = activityMapper.selectPage(page, wrapper);

        List<ActivityVO> vos = toVOList(result.getRecords());
        return PageResult.of(vos, result.getTotal(), result.getCurrent(), result.getSize());
    }

    /**
     * 活动详情（含我的报名状态）
     */
    public ActivityDetailVO detail(Long id, boolean needViewCount) {
        Activity activity = activityMapper.selectById(id);
        if (activity == null) {
            throw new BusinessException(ResultCode.ACTIVITY_NOT_FOUND);
        }

        // 非管理员看不到草稿/待审核/已驳回的活动
        LoginUser user = UserContext.get();
        boolean isAdmin = user != null && user.hasRole(RoleCode.ADMIN);
        if (!isAdmin && ActivityStatus.isUnpublished(activity.getStatus())) {
            boolean isOwner = user != null && clubService.leaderClubIds(user.getUserId())
                    .contains(activity.getClubId());
            if (!isOwner) {
                throw new BusinessException(ResultCode.ACTIVITY_NOT_FOUND);
            }
        }

        // 浏览量累加（Redis 优先，不可用直接落库）
        // 增量由 toVOList 统一叠加到 VO 上，这里不再重复累加
        if (needViewCount) {
            long redisCount = cacheService.incrViewCount(id);
            if (redisCount < 0) {
                activityMapper.incrViewCount(id);
                activity.setViewCount((activity.getViewCount() == null ? 0 : activity.getViewCount()) + 1);
            }
        }

        return toDetailVO(activity);
    }

    // ==================== 活动编辑 ====================

    /**
     * 创建活动
     */
    @Transactional(rollbackFor = Exception.class)
    public Long create(ActivitySaveDTO dto) {
        validateTime(dto);
        clubService.assertLeader(dto.getClubId());

        Activity activity = new Activity();
        copyProps(dto, activity);
        activity.setLeaderId(UserContext.getUserId());
        activity.setEnrolledCount(0);
        activity.setWaitlistCount(0);
        activity.setScoreAvg(java.math.BigDecimal.ZERO);
        activity.setCommentCount(0);
        activity.setViewCount(0);
        activity.setAuditUserId(null);
        activity.setAuditTime(null);
        activity.setAuditRemark(null);

        if (Boolean.TRUE.equals(dto.getSubmit())) {
            activity.setStatus(ActivityStatus.PENDING);
            activity.setCheckinCode(generateCheckinCode());
        } else {
            activity.setStatus(ActivityStatus.DRAFT);
        }
        activityMapper.insert(activity);

        // 埋点：新建时直接提交审核，同样要通知管理员
        // （「保存并提交审核」按钮走的是 create + submit=true，不经过 submit(id) 接口，
        //  早期只在这一处之外补埋点，导致该路径下管理员收不到任何通知）
        if (Boolean.TRUE.equals(dto.getSubmit())) {
            notifyActivitySubmitted(activity.getId(), activity.getTitle());
        }

        cacheService.evictStatsAfterCommit();
        return activity.getId();
    }

    /**
     * 编辑活动（仅草稿与已驳回可编辑内容；报名中允许改海报等非关键字段）
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(ActivitySaveDTO dto) {
        if (dto.getId() == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "缺少活动ID");
        }
        Activity exist = activityMapper.selectById(dto.getId());
        if (exist == null) {
            throw new BusinessException(ResultCode.ACTIVITY_NOT_FOUND);
        }
        clubService.assertLeader(exist.getClubId());

        if (ActivityStatus.isDenied(exist.getStatus())) {
            throw new BusinessException(ResultCode.ACTIVITY_STATUS_ERROR,
                    "该活动已被审核不通过，不能再修改或重新提交");
        }
        if (!ActivityStatus.isResubmittable(exist.getStatus())) {
            throw new BusinessException(ResultCode.ACTIVITY_STATUS_ERROR,
                    "仅草稿或已驳回的活动可以编辑，当前状态：" + ActivityStatus.text(exist.getStatus()));
        }
        validateTime(dto);

        Activity update = new Activity();
        update.setId(dto.getId());
        copyProps(dto, update);
        if (Boolean.TRUE.equals(dto.getSubmit())) {
            update.setStatus(ActivityStatus.PENDING);
            if (!StringUtils.hasText(exist.getCheckinCode())) {
                update.setCheckinCode(generateCheckinCode());
            }
        }
        activityMapper.updateById(update);

        // 埋点：编辑时勾选「保存并提交审核」，同样要通知管理员
        // （原状态是草稿/已驳回才会进入这里，因此必然是「新提交」而非「重复提交」）
        if (Boolean.TRUE.equals(dto.getSubmit()) && exist.getStatus() != ActivityStatus.PENDING) {
            notifyActivitySubmitted(exist.getId(), update.getTitle() == null ? exist.getTitle() : update.getTitle());
        }

        cacheService.evictStatsAfterCommit();
    }

    /**
     * 提交审核（草稿 → 待审核）
     */
    @Transactional(rollbackFor = Exception.class)
    public void submit(Long id) {
        Activity activity = activityMapper.selectById(id);
        if (activity == null) {
            throw new BusinessException(ResultCode.ACTIVITY_NOT_FOUND);
        }
        clubService.assertLeader(activity.getClubId());
        if (ActivityStatus.isDenied(activity.getStatus())) {
            throw new BusinessException(ResultCode.ACTIVITY_STATUS_ERROR, "该活动已被审核不通过，不能再提交审核");
        }
        if (!ActivityStatus.isResubmittable(activity.getStatus())) {
            throw new BusinessException(ResultCode.ACTIVITY_STATUS_ERROR, "当前状态不能提交审核");
        }
        Activity update = new Activity();
        update.setId(id);
        update.setStatus(ActivityStatus.PENDING);
        if (!StringUtils.hasText(activity.getCheckinCode())) {
            update.setCheckinCode(generateCheckinCode());
        }
        update.setAuditRemark(null);
        activityMapper.updateById(update);

        // 埋点：通知全部管理员有新的活动待审核（失败不影响提交）
        notifyActivitySubmitted(id, activity.getTitle());

        cacheService.evictStatsAfterCommit();
    }

    /**
     * 埋点：活动进入「待审核」后通知全部管理员
     * <p>把埋点抽成一个方法，是因为活动有三条路会进入待审核：</p>
     * <ul>
     *   <li>{@link #create}：新建时勾选「保存并提交审核」（submit=true）</li>
     *   <li>{@link #update}：编辑草稿/已驳回时勾选「保存并提交审核」</li>
     *   <li>{@link #submit}：列表里的「提交审核」按钮</li>
     * </ul>
     * <p>三条路必须发同一份通知，否则「有活动待审核」这件事会因为入口不同而漏报。</p>
     */
    private void notifyActivitySubmitted(Long activityId, String title) {
        notificationService.pushAdmins(NoticeCategory.MANAGE, NoticeBizType.ACTIVITY_SUBMIT,
                "新的活动待审核",
                (title == null ? "某活动" : "《" + title + "》") + " 已提交审核，请及时处理",
                NoticeLinkType.ACTIVITY_AUDIT, activityId);
    }

    /**
     * 管理员审核
     * <p>三种结果：</p>
     * <ul>
     *   <li>1 通过 —— 活动直接进入「报名中」（{@link ActivityStatus#SIGNUP_OPEN}）</li>
     *   <li>2 驳回 —— 进入「已驳回」（{@link ActivityStatus#REJECTED}），负责人可修改后重新提交；
     *       适合资料不全、时间地点写错这类只需要改一改就能再报的情况</li>
     *   <li>3 审核不通过 —— 进入「审核不通过」（{@link ActivityStatus#DENIED}），是终态：
     *       负责人既不能编辑也不能重新提交，只能另建活动。适合活动内容违规、
     *       被明令禁止这类修改也救不回来的情况</li>
     * </ul>
     * <p>2 与 3 都必须写明理由，理由会回显在负责人端。</p>
     */
    @Transactional(rollbackFor = Exception.class)
    public void audit(Long id, ActivityAuditDTO dto) {
        Activity activity = activityMapper.selectById(id);
        if (activity == null) {
            throw new BusinessException(ResultCode.ACTIVITY_NOT_FOUND);
        }
        if (activity.getStatus() != ActivityStatus.PENDING) {
            throw new BusinessException(ResultCode.ACTIVITY_NOT_AUDIT_TARGET);
        }
        int result = dto.getResult() == null ? 0 : dto.getResult();
        if (result != 1 && !StringUtils.hasText(dto.getRemark())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "驳回或审核不通过时必须填写审核意见");
        }

        int targetStatus = switch (result) {
            case 1 -> ActivityStatus.SIGNUP_OPEN;
            case 2 -> ActivityStatus.REJECTED;
            case 3 -> ActivityStatus.DENIED;
            default -> throw new BusinessException(ResultCode.BAD_REQUEST, "审核结果取值有误");
        };

        Activity update = new Activity();
        update.setId(id);
        update.setStatus(targetStatus);
        update.setAuditUserId(UserContext.getUserId());
        update.setAuditTime(LocalDateTime.now());
        update.setAuditRemark(dto.getRemark());
        activityMapper.updateById(update);

        String actionText = switch (result) {
            case 1 -> "通过";
            case 2 -> "驳回";
            default -> "审核不通过";
        };
        log.info("活动【{}】(id={}) 审核{}，审核人={}", activity.getTitle(), id, actionText, UserContext.getUserId());

        // 埋点：通知活动负责人（leaderId 为空回退社团负责人），失败不影响审核
        String title = switch (result) {
            case 1 -> "活动审核通过";
            case 2 -> "活动被驳回";
            default -> "活动审核不通过";
        };
        String content = switch (result) {
            case 1 -> "你提交的活动《" + activity.getTitle() + "》已通过审核，现已开放报名";
            case 2 -> "你提交的活动《" + activity.getTitle() + "》被驳回"
                    + (StringUtils.hasText(dto.getRemark()) ? "：" + dto.getRemark() : "") + "，可修改后重新提交";
            default -> "你提交的活动《" + activity.getTitle() + "》审核不通过"
                    + (StringUtils.hasText(dto.getRemark()) ? "：" + dto.getRemark() : "");
        };
        notificationService.pushActivityLeader(activity.getLeaderId(), activity.getClubId(),
                NoticeCategory.MANAGE, NoticeBizType.ACTIVITY_AUDIT, title, content,
                NoticeLinkType.ACTIVITY_AUDIT, id);

        cacheService.evictStatsAfterCommit();
    }

    /**
     * 删除活动（逻辑删除）
     * <p>管理员可删任意社团的活动，负责人只能删自己社团的；进行中的活动必须先结束或取消。</p>
     * <p>删除时同步清理该活动下的报名、签到与评价记录，避免学生端「我的报名」里残留
     * 指向已删活动的孤儿记录（{@code SignupService.toVOList} 按 activityId 批量查活动，
     * 活动被删后那些报名会渲染成空白标题）。</p>
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        Activity activity = activityMapper.selectById(id);
        if (activity == null) {
            throw new BusinessException(ResultCode.ACTIVITY_NOT_FOUND);
        }
        LoginUser user = UserContext.require();
        if (!user.hasRole(RoleCode.ADMIN)) {
            clubService.assertLeader(activity.getClubId());
        }
        if (activity.getStatus() == ActivityStatus.ONGOING) {
            throw new BusinessException(ResultCode.ACTIVITY_STATUS_ERROR, "进行中的活动不能删除，请先结束或取消活动");
        }
        removeActivityCascade(id);
        log.info("活动【{}】(id={}) 已被用户 {} 删除，并清理其报名/签到/评价记录",
                activity.getTitle(), id, user.getUserId());
        cacheService.evictStatsAfterCommit();
    }

    /**
     * 批量删除活动
     * <p>逐条校验权限与状态，能删的删掉、不能删的记下原因返回，避免一条进行中的活动
     * 把整批操作全部顶回去。返回结果里 {@code deletedCount} 是真正删掉的条数。</p>
     */
    @Transactional(rollbackFor = Exception.class)
    public BatchDeleteResultVO batchDelete(ActivityBatchDeleteDTO dto) {
        LoginUser user = UserContext.require();
        boolean isAdmin = user.hasRole(RoleCode.ADMIN);
        BatchDeleteResultVO result = new BatchDeleteResultVO();
        // 去重，避免同一个 id 传两次导致第二次报「活动不存在」
        for (Long id : new LinkedHashSet<>(dto.getIds())) {
            if (id == null) {
                continue;
            }
            Activity activity = activityMapper.selectById(id);
            if (activity == null) {
                result.addSkipped(id, "活动 #" + id, "活动不存在或已被删除");
                continue;
            }
            if (!isAdmin) {
                try {
                    clubService.assertLeader(activity.getClubId());
                } catch (BusinessException e) {
                    result.addSkipped(id, activity.getTitle(), "仅本社团负责人可以操作");
                    continue;
                }
            }
            if (activity.getStatus() == ActivityStatus.ONGOING) {
                result.addSkipped(id, activity.getTitle(), "进行中的活动不能删除，请先结束或取消");
                continue;
            }
            removeActivityCascade(id);
            result.setDeletedCount(result.getDeletedCount() + 1);
        }
        log.info("批量删除活动：请求 {} 条，删除 {} 条，跳过 {} 条，操作人={}",
                dto.getIds().size(), result.getDeletedCount(), result.getSkipped().size(), user.getUserId());
        if (result.getDeletedCount() > 0) {
            cacheService.evictStatsAfterCommit();
        }
        return result;
    }

    /**
     * 逻辑删除活动并清理其报名、签到、评价记录
     */
    private void removeActivityCascade(Long id) {
        signupMapper.delete(new LambdaQueryWrapper<ActivitySignup>()
                .eq(ActivitySignup::getActivityId, id));
        commentMapper.delete(new LambdaQueryWrapper<ActivityComment>()
                .eq(ActivityComment::getActivityId, id));
        checkinMapper.delete(new LambdaQueryWrapper<ActivityCheckin>()
                .eq(ActivityCheckin::getActivityId, id));
        activityMapper.deleteById(id);
    }

    /**
     * 取消活动
     */
    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long id) {
        Activity activity = activityMapper.selectById(id);
        if (activity == null) {
            throw new BusinessException(ResultCode.ACTIVITY_NOT_FOUND);
        }
        clubService.assertLeader(activity.getClubId());
        if (activity.getStatus() == ActivityStatus.FINISHED) {
            throw new BusinessException(ResultCode.ACTIVITY_STATUS_ERROR, "已结束的活动不能取消");
        }
        // 审核不通过是终态，不允许通过"取消"变相恢复成一个可展示的状态
        if (ActivityStatus.isDenied(activity.getStatus())) {
            throw new BusinessException(ResultCode.ACTIVITY_STATUS_ERROR, "该活动已被审核不通过，不能取消，请另建活动");
        }
        Activity update = new Activity();
        update.setId(id);
        update.setStatus(ActivityStatus.CANCELLED);
        activityMapper.updateById(update);
        cacheService.evictStatsAfterCommit();
    }

    // ==================== 内部方法 ====================

    /**
     * 时间合法性校验
     */
    private void validateTime(ActivitySaveDTO dto) {
        if (dto.getStartTime().isAfter(dto.getEndTime())) {
            throw new BusinessException(ResultCode.ACTIVITY_TIME_CONFLICT, "活动开始时间不能晚于结束时间");
        }
        if (dto.getSignupStartTime().isAfter(dto.getSignupEndTime())) {
            throw new BusinessException(ResultCode.ACTIVITY_TIME_CONFLICT, "报名开始时间不能晚于报名截止时间");
        }
        if (dto.getSignupEndTime().isAfter(dto.getStartTime())) {
            throw new BusinessException(ResultCode.ACTIVITY_TIME_CONFLICT, "报名截止时间不能晚于活动开始时间");
        }
    }

    private void copyProps(ActivitySaveDTO dto, Activity activity) {
        activity.setTitle(dto.getTitle());
        activity.setCover(dto.getCover());
        activity.setCategoryId(dto.getCategoryId());
        activity.setClubId(dto.getClubId());
        activity.setSummary(dto.getSummary());
        activity.setContent(dto.getContent());
        activity.setLocation(dto.getLocation());
        activity.setStartTime(dto.getStartTime());
        activity.setEndTime(dto.getEndTime());
        activity.setSignupStartTime(dto.getSignupStartTime());
        activity.setSignupEndTime(dto.getSignupEndTime());
        activity.setCapacity(dto.getCapacity());
        activity.setNeedAudit(dto.getNeedAudit() == null ? 0 : dto.getNeedAudit());
    }

    /**
     * 确保活动已有签到码，没有则生成并落库
     */
    @Transactional(rollbackFor = Exception.class)
    public String ensureCheckinCode(Long activityId) {
        Activity activity = activityMapper.selectById(activityId);
        if (activity == null) {
            throw new BusinessException(ResultCode.ACTIVITY_NOT_FOUND);
        }
        if (StringUtils.hasText(activity.getCheckinCode())) {
            return activity.getCheckinCode();
        }
        String code = generateCheckinCode();
        Activity update = new Activity();
        update.setId(activityId);
        update.setCheckinCode(code);
        activityMapper.updateById(update);
        return code;
    }

    /**
     * 生成签到码：CK + yyyyMMddHHmm + 3 位随机数
     */
    public String generateCheckinCode() {
        return "CK" + LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMddHHmm"))
                + String.format("%03d", new Random().nextInt(1000));
    }

    /**
     * 批量转换 VO（避免 N+1 查询）
     */
    public List<ActivityVO> toVOList(List<Activity> activities) {
        if (activities == null || activities.isEmpty()) {
            return List.of();
        }
        Set<Long> categoryIds = activities.stream().map(Activity::getCategoryId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Set<Long> clubIds = activities.stream().map(Activity::getClubId)
                .filter(Objects::nonNull).collect(Collectors.toSet());

        Map<Long, String> categoryMap = categoryIds.isEmpty() ? Map.of()
                : categoryMapper.selectByIds(categoryIds).stream()
                .collect(Collectors.toMap(ActivityCategory::getId, ActivityCategory::getName));
        Map<Long, String> clubMap = clubIds.isEmpty() ? Map.of()
                : clubMapper.selectByIds(clubIds).stream()
                .collect(Collectors.toMap(Club::getId, Club::getName));

        // 当前用户报名状态
        Long userId = UserContext.getUserIdOrNull();
        Map<Long, ActivitySignup> mySignupMap = new HashMap<>();
        Map<Long, LocalDateTime> myCheckinTimeMap = new HashMap<>();
        if (userId != null) {
            List<Long> ids = activities.stream().map(Activity::getId).collect(Collectors.toList());
            List<ActivitySignup> mySignups = signupMapper.selectList(new LambdaQueryWrapper<ActivitySignup>()
                    .eq(ActivitySignup::getUserId, userId)
                    .in(ActivitySignup::getActivityId, ids));
            for (ActivitySignup s : mySignups) {
                mySignupMap.put(s.getActivityId(), s);
            }
            checkinMapper.selectList(new LambdaQueryWrapper<ActivityCheckin>()
                            .select(ActivityCheckin::getActivityId, ActivityCheckin::getCheckinTime)
                            .eq(ActivityCheckin::getUserId, userId)
                            .in(ActivityCheckin::getActivityId, ids))
                    .forEach(c -> myCheckinTimeMap.merge(c.getActivityId(), c.getCheckinTime(),
                            (t1, t2) -> t1.isBefore(t2) ? t1 : t2));
        }

        // Redis 中尚未回写数据库的浏览量增量（一次 multiGet 批量取）
        Map<Long, Long> viewDeltas = cacheService.getViewDeltas(
                activities.stream().map(Activity::getId).collect(Collectors.toList()));

        // 审核人姓名批量取（负责人列表要显示「谁驳回的」）
        Set<Long> auditUserIds = activities.stream().map(Activity::getAuditUserId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, String> auditUserMap = auditUserIds.isEmpty() ? Map.of()
                : userMapper.selectByIds(auditUserIds).stream()
                .collect(Collectors.toMap(SysUser::getId, SysUser::getRealName));

        List<ActivityVO> vos = new ArrayList<>(activities.size());
        for (Activity a : activities) {
            ActivityVO vo = new ActivityVO();
            vo.setId(a.getId());
            vo.setTitle(a.getTitle());
            vo.setCover(a.getCover());
            vo.setCategoryId(a.getCategoryId());
            vo.setCategoryName(categoryMap.get(a.getCategoryId()));
            vo.setClubId(a.getClubId());
            vo.setClubName(clubMap.get(a.getClubId()));
            vo.setLeaderId(a.getLeaderId());
            vo.setSummary(a.getSummary());
            vo.setLocation(a.getLocation());
            vo.setStartTime(a.getStartTime());
            vo.setEndTime(a.getEndTime());
            vo.setSignupStartTime(a.getSignupStartTime());
            vo.setSignupEndTime(a.getSignupEndTime());
            vo.setCapacity(a.getCapacity());
            vo.setEnrolledCount(a.getEnrolledCount());
            vo.setWaitlistCount(a.getWaitlistCount());
            vo.setNeedAudit(a.getNeedAudit());
            vo.setStatus(a.getStatus());
            vo.setStatusText(ActivityStatus.text(a.getStatus()));
            vo.setScoreAvg(a.getScoreAvg());
            vo.setCommentCount(a.getCommentCount());
            // 数据库里的 view_count 只包含已回写的部分，把 Redis 里的待回写增量加上，
            // 保证列表页与详情页看到的浏览量一致
            int viewCount = a.getViewCount() == null ? 0 : a.getViewCount();
            Long delta = viewDeltas.get(a.getId());
            if (delta != null && delta > 0) {
                viewCount = (int) Math.min(Integer.MAX_VALUE, viewCount + delta);
            }
            vo.setViewCount(viewCount);
            vo.setCreateTime(a.getCreateTime());
            vo.setRemainCount(Math.max(0, (a.getCapacity() == null ? 0 : a.getCapacity())
                    - (a.getEnrolledCount() == null ? 0 : a.getEnrolledCount())));

            ActivitySignup my = mySignupMap.get(a.getId());
            if (my != null) {
                vo.setMySignupId(my.getId());
                vo.setMySignupStatus(my.getStatus());
                vo.setMyCheckinStatus(my.getCheckinStatus());
            }
            vo.setCanSignup(canSignup(a, my));
            vo.setMyCheckinTime(myCheckinTimeMap.get(a.getId()));

            Integer checkinMode = a.getCheckinMode();
            vo.setCheckinMode(checkinMode);
            vo.setCheckinModeText(CheckinMode.text(checkinMode));
            LocalDateTime now = LocalDateTime.now().withNano(0);
            boolean inWindow = checkinMode != null && a.getCheckinStartTime() != null
                    && a.getCheckinEndTime() != null
                    && !now.isBefore(a.getCheckinStartTime()) && now.isBefore(a.getCheckinEndTime());
            if (inWindow) {
                vo.setCheckinWindowStatus("进行中");
            } else if (checkinMode == null || a.getCheckinStartTime() == null) {
                vo.setCheckinWindowStatus("未发起");
            } else if (now.isBefore(a.getCheckinStartTime())) {
                vo.setCheckinWindowStatus("未开始");
            } else {
                vo.setCheckinWindowStatus("已结束");
            }
            vo.setCanCheckin(my != null && my.getStatus() == SignupStatus.APPROVED
                    && (my.getCheckinStatus() == null || my.getCheckinStatus() == 0)
                    && inWindow && a.getStatus() != ActivityStatus.FINISHED);
            // 审核结果：驳回原因要能直接出现在列表里，负责人不用点进编辑页才知道为什么被拒
            vo.setAuditUserId(a.getAuditUserId());
            vo.setAuditUserName(a.getAuditUserId() == null ? null : auditUserMap.get(a.getAuditUserId()));
            vo.setAuditTime(a.getAuditTime());
            vo.setAuditRemark(a.getAuditRemark());
            vos.add(vo);
        }
        return vos;
    }

    private ActivityDetailVO toDetailVO(Activity a) {
        ActivityDetailVO vo = new ActivityDetailVO();
        List<ActivityVO> single = toVOList(List.of(a));
        if (!single.isEmpty()) {
            ActivityVO base = single.get(0);
            vo.setId(base.getId());
            vo.setTitle(base.getTitle());
            vo.setCover(base.getCover());
            vo.setCategoryId(base.getCategoryId());
            vo.setCategoryName(base.getCategoryName());
            vo.setClubId(base.getClubId());
            vo.setClubName(base.getClubName());
            vo.setLeaderId(base.getLeaderId());
            vo.setSummary(base.getSummary());
            vo.setLocation(base.getLocation());
            vo.setStartTime(base.getStartTime());
            vo.setEndTime(base.getEndTime());
            vo.setSignupStartTime(base.getSignupStartTime());
            vo.setSignupEndTime(base.getSignupEndTime());
            vo.setCapacity(base.getCapacity());
            vo.setEnrolledCount(base.getEnrolledCount());
            vo.setWaitlistCount(base.getWaitlistCount());
            vo.setNeedAudit(base.getNeedAudit());
            vo.setStatus(base.getStatus());
            vo.setStatusText(base.getStatusText());
            vo.setScoreAvg(base.getScoreAvg());
            vo.setCommentCount(base.getCommentCount());
            vo.setViewCount(base.getViewCount());
            vo.setCreateTime(base.getCreateTime());
            vo.setRemainCount(base.getRemainCount());
            vo.setMySignupStatus(base.getMySignupStatus());
            vo.setMySignupId(base.getMySignupId());
            vo.setMyCheckinStatus(base.getMyCheckinStatus());
            vo.setMyCheckinTime(base.getMyCheckinTime());
            vo.setCheckinMode(base.getCheckinMode());
            vo.setCheckinModeText(base.getCheckinModeText());
            vo.setCheckinWindowStatus(base.getCheckinWindowStatus());
            vo.setCanCheckin(base.getCanCheckin());
            vo.setCanSignup(base.getCanSignup());
        }
        vo.setContent(a.getContent());
        vo.setAuditUserId(a.getAuditUserId());
        vo.setAuditTime(a.getAuditTime());
        vo.setAuditRemark(a.getAuditRemark());
        vo.setUpdateTime(a.getUpdateTime());
        if (a.getAuditUserId() != null) {
            SysUser auditor = userMapper.selectById(a.getAuditUserId());
            if (auditor != null) {
                vo.setAuditUserName(auditor.getRealName());
            }
        }
        if (a.getLeaderId() != null) {
            SysUser leader = userMapper.selectById(a.getLeaderId());
            if (leader != null) {
                vo.setLeaderName(leader.getRealName());
            }
        }
        return vo;
    }

    /**
     * 是否可报名
     */
    private boolean canSignup(Activity a, ActivitySignup my) {
        if (my != null && (my.getStatus() == SignupStatus.PENDING
                || my.getStatus() == SignupStatus.APPROVED
                || my.getStatus() == SignupStatus.WAITLIST)) {
            return false;
        }
        if (a.getStatus() == null || a.getStatus() != ActivityStatus.SIGNUP_OPEN) {
            return false;
        }
        LocalDateTime now = LocalDateTime.now();
        if (a.getSignupStartTime() != null && now.isBefore(a.getSignupStartTime())) {
            return false;
        }
        if (a.getSignupEndTime() != null && now.isAfter(a.getSignupEndTime())) {
            return false;
        }
        return true;
    }
}
