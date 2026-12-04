package com.club.platform.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.club.platform.common.BusinessException;
import com.club.platform.common.PageResult;
import com.club.platform.common.ResultCode;
import com.club.platform.constant.CacheKeys;
import com.club.platform.constant.ClubApplyStatus;
import com.club.platform.constant.NoticeBizType;
import com.club.platform.constant.NoticeCategory;
import com.club.platform.constant.NoticeLinkType;
import com.club.platform.constant.RoleCode;
import com.club.platform.dto.CategorySaveDTO;
import com.club.platform.dto.ClubApplyAuditDTO;
import com.club.platform.dto.ClubApplyQueryDTO;
import com.club.platform.dto.ClubApplySaveDTO;
import com.club.platform.dto.ClubQueryDTO;
import com.club.platform.dto.ClubSaveDTO;
import com.club.platform.entity.*;
import com.club.platform.mapper.*;
import com.club.platform.security.LoginUser;
import com.club.platform.security.UserContext;
import com.club.platform.vo.ClubApplyVO;
import com.club.platform.vo.ClubMemberVO;
import com.club.platform.vo.ClubVO;
import com.club.platform.vo.MyClubVO;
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
 * 社团服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ClubService {

    private final ClubMapper clubMapper;
    private final ClubCategoryMapper clubCategoryMapper;
    private final ClubMemberMapper clubMemberMapper;
    private final ClubApplyMapper clubApplyMapper;
    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final ActivityMapper activityMapper;
    private final CacheService cacheService;
    private final ObjectMapper objectMapper;
    private final NotificationService notificationService;

    // ==================== 社团分类 ====================

    public List<ClubCategory> listCategories() {
        String cached = cacheService.getJson(CacheKeys.CLUB_CATEGORY);
        if (cached != null) {
            try {
                return objectMapper.readValue(cached, new TypeReference<List<ClubCategory>>() {
                });
            } catch (Exception e) {
                log.debug("社团分类缓存反序列化失败，回落数据库：{}", e.getMessage());
            }
        }
        List<ClubCategory> list = clubCategoryMapper.selectList(new LambdaQueryWrapper<ClubCategory>()
                .orderByAsc(ClubCategory::getSort));
        try {
            cacheService.setJson(CacheKeys.CLUB_CATEGORY,
                    objectMapper.writeValueAsString(list), CacheKeys.CATEGORY_TTL_SECONDS);
        } catch (Exception e) {
            log.debug("社团分类缓存写入失败：{}", e.getMessage());
        }
        return list;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long saveCategory(CategorySaveDTO dto) {
        Long exists = clubCategoryMapper.selectCount(new LambdaQueryWrapper<ClubCategory>()
                .eq(ClubCategory::getName, dto.getName())
                .ne(dto.getId() != null, ClubCategory::getId, dto.getId()));
        if (exists != null && exists > 0) {
            throw new BusinessException("分类名称已存在");
        }
        ClubCategory entity = new ClubCategory();
        entity.setId(dto.getId());
        entity.setName(dto.getName());
        entity.setIcon(dto.getIcon());
        entity.setSort(dto.getSort() == null ? 0 : dto.getSort());
        entity.setStatus(dto.getStatus() == null ? 1 : dto.getStatus());
        if (dto.getId() == null) {
            clubCategoryMapper.insert(entity);
        } else {
            clubCategoryMapper.updateById(entity);
        }
        cacheService.delete(CacheKeys.CLUB_CATEGORY);
        return entity.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteCategory(Long id) {
        Long using = clubMapper.selectCount(new LambdaQueryWrapper<Club>()
                .eq(Club::getCategoryId, id));
        if (using != null && using > 0) {
            throw new BusinessException(ResultCode.CATEGORY_IN_USE, "该分类下还有社团，无法删除");
        }
        clubCategoryMapper.deleteById(id);
        cacheService.delete(CacheKeys.CLUB_CATEGORY);
    }

    // ==================== 社团 ====================

    /**
     * 分页查询社团
     */
    public PageResult<ClubVO> pageClubs(ClubQueryDTO query) {
        Page<Club> page = new Page<>(query.getCurrent(), query.getSize());
        LambdaQueryWrapper<Club> wrapper = new LambdaQueryWrapper<Club>()
                .eq(query.getCategoryId() != null, Club::getCategoryId, query.getCategoryId())
                .eq(query.getStatus() != null, Club::getStatus, query.getStatus())
                .and(StringUtils.hasText(query.getKeyword()), w -> w
                        .like(Club::getName, query.getKeyword())
                        .or().like(Club::getIntro, query.getKeyword()))
                .orderByDesc(Club::getCreateTime);

        // 负责人社团管理：只返回自己担任负责人的社团（管理员仍可见全部）
        if (Boolean.TRUE.equals(query.getMine())) {
            LoginUser user = UserContext.require();
            if (!user.hasRole(RoleCode.ADMIN)) {
                wrapper.eq(Club::getPresidentId, user.getUserId());
            }
        }

        Page<Club> result = clubMapper.selectPage(page, wrapper);
        List<ClubVO> vos = result.getRecords().stream().map(this::toVO).collect(Collectors.toList());
        return PageResult.of(vos, result.getTotal(), result.getCurrent(), result.getSize());
    }

    /**
     * 社团详情
     */
    public ClubVO detail(Long id) {
        Club club = clubMapper.selectById(id);
        if (club == null) {
            throw new BusinessException(ResultCode.CLUB_NOT_FOUND);
        }
        return toVO(club);
    }

    /**
     * 新增或编辑社团
     */
    @Transactional(rollbackFor = Exception.class)
    public Long saveClub(ClubSaveDTO dto) {
        LoginUser user = UserContext.require();
        boolean isAdmin = user.hasRole(RoleCode.ADMIN);

        // 负责人只能编辑自己负责的社团，且只能改基础资料
        if (!isAdmin) {
            if (dto.getId() == null) {
                throw new BusinessException(ResultCode.FORBIDDEN, "仅管理员可以新增社团");
            }
            // 数据级校验：必须是自己担任负责人的社团，防止越权改别人的社团
            assertLeader(dto.getId());
            if (dto.getPresidentId() != null) {
                throw new BusinessException(ResultCode.FORBIDDEN, "仅管理员可以指定负责人");
            }
        }

        Long exists = clubMapper.selectCount(new LambdaQueryWrapper<Club>()
                .eq(Club::getName, dto.getName())
                .ne(dto.getId() != null, Club::getId, dto.getId()));
        if (exists != null && exists > 0) {
            throw new BusinessException("社团名称已存在");
        }
        Club entity = new Club();
        entity.setId(dto.getId());
        entity.setName(dto.getName());
        entity.setCategoryId(dto.getCategoryId());
        entity.setLogo(dto.getLogo());
        entity.setIntro(dto.getIntro());

        if (isAdmin) {
            // 负责人与状态仅管理员可改
            entity.setPresidentId(dto.getPresidentId());
            entity.setStatus(dto.getStatus() == null ? 1 : dto.getStatus());
        }

        if (dto.getId() == null) {
            entity.setMemberCount(0);
            clubMapper.insert(entity);
        } else {
            clubMapper.updateById(entity);
        }

        // 设置负责人：同时授予 LEADER 角色并写入成员表
        if (isAdmin && dto.getPresidentId() != null) {
            bindPresident(entity.getId(), dto.getPresidentId());
        }
        cacheService.evictStatsAfterCommit();
        return entity.getId();
    }

    /**
     * 删除社团
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteClub(Long id) {
        Long activityCount = activityMapper.selectCount(new LambdaQueryWrapper<Activity>()
                .eq(Activity::getClubId, id));
        if (activityCount != null && activityCount > 0) {
            throw new BusinessException("该社团下还有活动，无法删除，请先处理活动");
        }
        clubMemberMapper.delete(new LambdaQueryWrapper<ClubMember>().eq(ClubMember::getClubId, id));
        clubApplyMapper.delete(new LambdaQueryWrapper<ClubApply>().eq(ClubApply::getClubId, id));
        clubMapper.deleteById(id);
        cacheService.evictStatsAfterCommit();
    }

    /**
     * 查询某用户作为负责人的社团
     */
    public List<ClubVO> listByPresident(Long userId) {
        List<Club> clubs = clubMapper.selectList(new LambdaQueryWrapper<Club>()
                .eq(Club::getPresidentId, userId)
                .eq(Club::getStatus, 1));
        return clubs.stream().map(this::toVO).collect(Collectors.toList());
    }

    /**
     * 当前用户的负责人社团ID列表
     */
    public List<Long> leaderClubIds(Long userId) {
        return clubMapper.selectList(new LambdaQueryWrapper<Club>()
                        .select(Club::getId)
                        .eq(Club::getPresidentId, userId)
                        .eq(Club::getStatus, 1))
                .stream().map(Club::getId).collect(Collectors.toList());
    }

    // ==================== 社团成员 ====================

    /**
     * 我加入的社团（学生端「我的社团」）
     * <p>按 club_member 表中 status=1 的在册成员关系查询，
     * 同时带出我在该社团内的角色、加入时间与社团的基本信息。</p>
     */
    public PageResult<MyClubVO> pageMyJoinedClubs(ClubQueryDTO query) {
        Long userId = UserContext.getUserId();

        List<ClubMember> relations = clubMemberMapper.selectList(new LambdaQueryWrapper<ClubMember>()
                .eq(ClubMember::getUserId, userId)
                .eq(ClubMember::getStatus, 1)
                .orderByDesc(ClubMember::getJoinTime));
        if (relations.isEmpty()) {
            return PageResult.empty(query.getCurrent(), query.getSize());
        }

        Map<Long, Integer> roleMap = new HashMap<>();
        Map<Long, LocalDateTime> joinTimeMap = new HashMap<>();
        for (ClubMember m : relations) {
            roleMap.put(m.getClubId(), m.getRole());
            joinTimeMap.put(m.getClubId(), m.getJoinTime());
        }

        long current = query.getCurrent() == null || query.getCurrent() < 1 ? 1 : query.getCurrent();
        long size = query.getSize() == null || query.getSize() < 1 ? 10 : query.getSize();

        LambdaQueryWrapper<Club> wrapper = new LambdaQueryWrapper<Club>()
                .in(Club::getId, roleMap.keySet())
                .and(StringUtils.hasText(query.getKeyword()), w -> w
                        .like(Club::getName, query.getKeyword())
                        .or().like(Club::getIntro, query.getKeyword()))
                .orderByDesc(Club::getCreateTime);

        Page<Club> page = clubMapper.selectPage(new Page<>(current, size), wrapper);
        List<MyClubVO> vos = page.getRecords().stream().map(club -> {
            MyClubVO vo = new MyClubVO();
            vo.setId(club.getId());
            vo.setName(club.getName());
            vo.setCategoryId(club.getCategoryId());
            vo.setLogo(club.getLogo());
            vo.setIntro(club.getIntro());
            vo.setPresidentId(club.getPresidentId());
            vo.setMemberCount(club.getMemberCount());
            vo.setStatus(club.getStatus());
            vo.setMyRole(roleMap.get(club.getId()));
            vo.setJoinTime(joinTimeMap.get(club.getId()));

            ClubCategory category = clubCategoryMapper.selectById(club.getCategoryId());
            if (category != null) {
                vo.setCategoryName(category.getName());
            }
            if (club.getPresidentId() != null) {
                SysUser president = userMapper.selectById(club.getPresidentId());
                if (president != null) {
                    vo.setPresidentName(president.getRealName());
                }
            }
            Long activityCount = activityMapper.selectCount(new LambdaQueryWrapper<Activity>()
                    .eq(Activity::getClubId, club.getId()));
            vo.setActivityCount(activityCount == null ? 0L : activityCount);
            return vo;
        }).collect(Collectors.toList());

        return PageResult.of(vos, page.getTotal(), page.getCurrent(), page.getSize());
    }

    /**
     * 我加入的社团数量（学生端角标用）
     */
    public Long countMyJoinedClubs() {
        Long userId = UserContext.getUserId();
        return clubMemberMapper.selectCount(new LambdaQueryWrapper<ClubMember>()
                .eq(ClubMember::getUserId, userId)
                .eq(ClubMember::getStatus, 1));
    }

    public List<ClubMemberVO> listMembers(Long clubId) {
        List<ClubMember> members = clubMemberMapper.selectList(new LambdaQueryWrapper<ClubMember>()
                .eq(ClubMember::getClubId, clubId)
                .eq(ClubMember::getStatus, 1)
                .orderByDesc(ClubMember::getRole)
                .orderByAsc(ClubMember::getJoinTime));
        if (members.isEmpty()) {
            return List.of();
        }
        List<Long> userIds = members.stream().map(ClubMember::getUserId).collect(Collectors.toList());
        Map<Long, SysUser> userMap = userMapper.selectByIds(userIds).stream()
                .collect(Collectors.toMap(SysUser::getId, u -> u));

        return members.stream().map(m -> {
            ClubMemberVO vo = new ClubMemberVO();
            vo.setId(m.getId());
            vo.setUserId(m.getUserId());
            vo.setRole(m.getRole());
            vo.setStatus(m.getStatus());
            SysUser user = userMap.get(m.getUserId());
            if (user != null) {
                vo.setUsername(user.getUsername());
                vo.setRealName(user.getRealName());
                vo.setStudentNo(user.getStudentNo());
                vo.setCollege(user.getCollege());
                vo.setMajor(user.getMajor());
                vo.setClassName(user.getClassName());
                vo.setAvatar(user.getAvatar());
            }
            return vo;
        }).collect(Collectors.toList());
    }

    /**
     * 学生申请加入社团（语义变更：不再直接写 club_member，改为提交入社申请）
     * <p>保留原方法名与 {@code POST /api/club/{id}/join} 路径不变，前端与小程序无需改动。</p>
     */
    @Transactional(rollbackFor = Exception.class)
    public void joinClub(Long clubId) {
        joinClub(clubId, null);
    }

    /**
     * 学生申请加入社团（可附带申请说明）
     *
     * @param applyRemark 申请说明，可为空
     */
    @Transactional(rollbackFor = Exception.class)
    public void joinClub(Long clubId, String applyRemark) {
        Long userId = UserContext.getUserId();
        Club club = clubMapper.selectById(clubId);
        if (club == null) {
            throw new BusinessException(ResultCode.CLUB_NOT_FOUND);
        }
        Long exists = clubMemberMapper.selectCount(new LambdaQueryWrapper<ClubMember>()
                .eq(ClubMember::getClubId, clubId)
                .eq(ClubMember::getUserId, userId)
                .eq(ClubMember::getStatus, 1));
        if (exists != null && exists > 0) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "你已经是该社团成员");
        }

        ClubApply apply = clubApplyMapper.selectOne(new LambdaQueryWrapper<ClubApply>()
                .eq(ClubApply::getClubId, clubId)
                .eq(ClubApply::getUserId, userId)
                .orderByDesc(ClubApply::getId)
                .last("LIMIT 1"));

        if (apply != null && Objects.equals(apply.getStatus(), ClubApplyStatus.PENDING)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "你已提交过申请，请等待负责人审核");
        }

        if (apply == null) {
            apply = new ClubApply();
            apply.setClubId(clubId);
            apply.setUserId(userId);
            apply.setStatus(ClubApplyStatus.PENDING);
            apply.setApplyRemark(trimRemark(applyRemark));
            apply.setCreateTime(LocalDateTime.now());
            clubApplyMapper.insert(apply);
        } else {
            // 被拒后重新申请：复用同一行，重置审核信息与申请时间
            // 注意：updateById 默认忽略 null 字段，置空必须用 UpdateWrapper 显式 set null
            clubApplyMapper.update(null, new LambdaUpdateWrapper<ClubApply>()
                    .eq(ClubApply::getId, apply.getId())
                    .set(ClubApply::getStatus, ClubApplyStatus.PENDING)
                    .set(ClubApply::getApplyRemark, trimRemark(applyRemark))
                    .set(ClubApply::getAuditUserId, null)
                    .set(ClubApply::getAuditTime, null)
                    .set(ClubApply::getAuditRemark, null)
                    .set(ClubApply::getCreateTime, LocalDateTime.now()));
        }

        // 埋点：通知社团负责人（失败不影响主流程）
        SysUser applicant = userMapper.selectById(userId);
        String studentName = applicant == null || !StringUtils.hasText(applicant.getRealName())
                ? "某位同学" : applicant.getRealName();
        notificationService.pushClubLeader(clubId, NoticeCategory.CLUB, NoticeBizType.CLUB_APPLY_SUBMIT,
                "新的入社申请", studentName + " 申请加入 " + club.getName(),
                NoticeLinkType.CLUB_APPLY_AUDIT, clubId);
    }

    // ==================== 入社申请审核 ====================

    /**
     * 入社申请分页（负责人只能看自己社团的，管理员可看全部）
     */
    public PageResult<ClubApplyVO> pageApplies(ClubApplyQueryDTO query) {
        LoginUser user = UserContext.require();
        long current = query.getCurrent() == null || query.getCurrent() < 1 ? 1 : query.getCurrent();
        long size = query.getSize() == null || query.getSize() < 1 ? 10 : query.getSize();

        LambdaQueryWrapper<ClubApply> wrapper = new LambdaQueryWrapper<ClubApply>()
                .eq(query.getStatus() != null, ClubApply::getStatus, query.getStatus())
                .orderByAsc(ClubApply::getStatus)
                .orderByDesc(ClubApply::getCreateTime)
                .orderByDesc(ClubApply::getId);

        if (!user.hasRole(RoleCode.ADMIN)) {
            List<Long> clubIds = leaderClubIds(user.getUserId());
            if (clubIds.isEmpty()) {
                return PageResult.empty(current, size);
            }
            if (query.getClubId() != null && !clubIds.contains(query.getClubId())) {
                return PageResult.empty(current, size);
            }
            wrapper.eq(query.getClubId() != null, ClubApply::getClubId, query.getClubId())
                    .in(query.getClubId() == null, ClubApply::getClubId, clubIds);
        } else {
            wrapper.eq(query.getClubId() != null, ClubApply::getClubId, query.getClubId());
        }

        Page<ClubApply> page = clubApplyMapper.selectPage(new Page<>(current, size), wrapper);
        List<ClubApplyVO> vos = page.getRecords().stream().map(this::toApplyVO).collect(Collectors.toList());
        return PageResult.of(vos, page.getTotal(), page.getCurrent(), page.getSize());
    }

    /**
     * 审核入社申请
     *
     * @param applyId 申请ID
     * @param dto     result=1 通过 / result=2 拒绝
     */
    @Transactional(rollbackFor = Exception.class)
    public void auditApply(Long applyId, ClubApplyAuditDTO dto) {
        ClubApply apply = clubApplyMapper.selectById(applyId);
        if (apply == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "入社申请不存在");
        }
        assertLeader(apply.getClubId());

        int result = dto.getResult() == null ? 0 : dto.getResult();
        if (result != 1 && result != 2) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "审核结果取值有误");
        }
        boolean reject = result == 2;
        if (reject && !StringUtils.hasText(dto.getRemark())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "拒绝时必须填写原因");
        }
        if (!Objects.equals(apply.getStatus(), ClubApplyStatus.PENDING)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "该申请已处理");
        }

        Club club = clubMapper.selectById(apply.getClubId());
        if (club == null) {
            throw new BusinessException(ResultCode.CLUB_NOT_FOUND);
        }

        apply.setStatus(reject ? ClubApplyStatus.REJECTED : ClubApplyStatus.APPROVED);
        apply.setAuditUserId(UserContext.getUserId());
        apply.setAuditTime(LocalDateTime.now());
        apply.setAuditRemark(dto.getRemark());
        clubApplyMapper.updateById(apply);

        if (!reject) {
            // 写入成员（club_member 有 uk_club_user 唯一键，已存在则改回在册）
            ClubMember existMember = clubMemberMapper.selectOne(new LambdaQueryWrapper<ClubMember>()
                    .eq(ClubMember::getClubId, apply.getClubId())
                    .eq(ClubMember::getUserId, apply.getUserId()));
            if (existMember == null) {
                ClubMember member = new ClubMember();
                member.setClubId(apply.getClubId());
                member.setUserId(apply.getUserId());
                member.setRole(1);
                member.setStatus(1);
                clubMemberMapper.insert(member);
            } else {
                existMember.setRole(1);
                existMember.setStatus(1);
                clubMemberMapper.updateById(existMember);
            }
            Club update = new Club();
            update.setId(club.getId());
            update.setMemberCount(club.getMemberCount() == null ? 1 : club.getMemberCount() + 1);
            clubMapper.updateById(update);
        }

        // 埋点：通知申请人（失败不影响主流程）
        String title = reject ? "入社申请未通过" : "入社申请已通过";
        String content = reject
                ? "你申请加入 " + club.getName() + " 未通过" + (StringUtils.hasText(dto.getRemark()) ? "：" + dto.getRemark() : "")
                : "你申请加入 " + club.getName() + " 已通过，欢迎加入！";
        notificationService.push(apply.getUserId(), NoticeCategory.CLUB, NoticeBizType.CLUB_APPLY_RESULT,
                title, content, NoticeLinkType.CLUB_APPLY_RESULT, club.getId());

        log.info("入社申请审核 applyId={} clubId={} userId={} result={}",
                applyId, apply.getClubId(), apply.getUserId(), result);
    }

    /**
     * 统计某社团某状态的申请数（负责人/管理员）
     */
    public Long countApply(Long clubId, Integer status) {
        assertLeader(clubId);
        return clubApplyMapper.selectCount(new LambdaQueryWrapper<ClubApply>()
                .eq(ClubApply::getClubId, clubId)
                .eq(status != null, ClubApply::getStatus, status));
    }

    /**
     * 当前用户在某社团的申请记录（无则返回 null）
     */
    public ClubApplyVO myApply(Long clubId) {
        Long userId = UserContext.getUserId();
        ClubApply apply = clubApplyMapper.selectOne(new LambdaQueryWrapper<ClubApply>()
                .eq(ClubApply::getClubId, clubId)
                .eq(ClubApply::getUserId, userId)
                .orderByDesc(ClubApply::getId)
                .last("LIMIT 1"));
        return apply == null ? null : toApplyVO(apply);
    }

    /**
     * 退出社团
     */
    @Transactional(rollbackFor = Exception.class)
    public void quitClub(Long clubId) {
        Long userId = UserContext.getUserId();
        Club club = clubMapper.selectById(clubId);
        if (club == null) {
            throw new BusinessException(ResultCode.CLUB_NOT_FOUND);
        }
        if (Objects.equals(club.getPresidentId(), userId)) {
            throw new BusinessException("负责人不能退出社团，请先移交负责人身份");
        }
        int deleted = clubMemberMapper.delete(new LambdaQueryWrapper<ClubMember>()
                .eq(ClubMember::getClubId, clubId)
                .eq(ClubMember::getUserId, userId));
        if (deleted > 0) {
            Club update = new Club();
            update.setId(clubId);
            update.setMemberCount(Math.max(0, (club.getMemberCount() == null ? 1 : club.getMemberCount()) - 1));
            clubMapper.updateById(update);
        }
    }

    /**
     * 负责人移除成员
     */
    @Transactional(rollbackFor = Exception.class)
    public void removeMember(Long clubId, Long userId) {
        assertLeader(clubId);
        Club club = clubMapper.selectById(clubId);
        if (club != null && Objects.equals(club.getPresidentId(), userId)) {
            throw new BusinessException("不能移除社团负责人");
        }
        int deleted = clubMemberMapper.delete(new LambdaQueryWrapper<ClubMember>()
                .eq(ClubMember::getClubId, clubId)
                .eq(ClubMember::getUserId, userId));
        if (deleted > 0 && club != null) {
            Club update = new Club();
            update.setId(clubId);
            update.setMemberCount(Math.max(0, (club.getMemberCount() == null ? 1 : club.getMemberCount()) - 1));
            clubMapper.updateById(update);
        }
    }

    /**
     * 校验当前用户是否是该社团负责人（管理员放行）
     */
    public void assertLeader(Long clubId) {
        LoginUser user = UserContext.require();
        if (user.hasRole(RoleCode.ADMIN)) {
            return;
        }
        Club club = clubMapper.selectById(clubId);
        if (club == null || !Objects.equals(club.getPresidentId(), user.getUserId())) {
            throw new BusinessException(ResultCode.NOT_CLUB_LEADER);
        }
    }

    // ==================== 内部方法 ====================

    /**
     * 绑定负责人：写入成员表 + 授予 LEADER 角色
     */
    private void bindPresident(Long clubId, Long presidentId) {
        // 成员表 upsert
        ClubMember existMember = clubMemberMapper.selectOne(new LambdaQueryWrapper<ClubMember>()
                .eq(ClubMember::getClubId, clubId)
                .eq(ClubMember::getUserId, presidentId));
        if (existMember == null) {
            ClubMember member = new ClubMember();
            member.setClubId(clubId);
            member.setUserId(presidentId);
            member.setRole(2);
            member.setStatus(1);
            clubMemberMapper.insert(member);
        } else {
            existMember.setRole(2);
            existMember.setStatus(1);
            clubMemberMapper.updateById(existMember);
        }

        // 授予 LEADER 角色
        SysRole leaderRole = roleMapper.selectOne(new LambdaQueryWrapper<SysRole>()
                .eq(SysRole::getRoleCode, RoleCode.LEADER));
        if (leaderRole == null) {
            return;
        }
        Long has = userRoleMapper.selectCount(new LambdaQueryWrapper<SysUserRole>()
                .eq(SysUserRole::getUserId, presidentId)
                .eq(SysUserRole::getRoleId, leaderRole.getId()));
        if (has == null || has == 0) {
            SysUserRole ur = new SysUserRole();
            ur.setUserId(presidentId);
            ur.setRoleId(leaderRole.getId());
            userRoleMapper.insert(ur);
        }
    }

    private ClubVO toVO(Club club) {
        ClubVO vo = new ClubVO();
        vo.setId(club.getId());
        vo.setName(club.getName());
        vo.setCategoryId(club.getCategoryId());
        vo.setLogo(club.getLogo());
        vo.setIntro(club.getIntro());
        vo.setPresidentId(club.getPresidentId());
        vo.setMemberCount(club.getMemberCount());
        vo.setStatus(club.getStatus());
        vo.setCreateTime(club.getCreateTime());

        ClubCategory category = clubCategoryMapper.selectById(club.getCategoryId());
        if (category != null) {
            vo.setCategoryName(category.getName());
        }
        if (club.getPresidentId() != null) {
            SysUser president = userMapper.selectById(club.getPresidentId());
            if (president != null) {
                vo.setPresidentName(president.getRealName());
            }
        }
        Long activityCount = activityMapper.selectCount(new LambdaQueryWrapper<Activity>()
                .eq(Activity::getClubId, club.getId()));
        vo.setActivityCount(activityCount == null ? 0L : activityCount);

        // 我的入社申请状态（未登录或没有申请记录则为 null）
        Long userId = UserContext.getUserIdOrNull();
        if (userId != null) {
            ClubApply myApply = clubApplyMapper.selectOne(new LambdaQueryWrapper<ClubApply>()
                    .eq(ClubApply::getClubId, club.getId())
                    .eq(ClubApply::getUserId, userId)
                    .orderByDesc(ClubApply::getId)
                    .last("LIMIT 1"));
            if (myApply != null) {
                vo.setMyApplyStatus(myApply.getStatus());
            }
        }

        // 待审核申请数：仅负责人与管理员可见
        LoginUser current = UserContext.get();
        if (current != null && (current.hasRole(RoleCode.ADMIN)
                || Objects.equals(club.getPresidentId(), current.getUserId()))) {
            Long pending = clubApplyMapper.selectCount(new LambdaQueryWrapper<ClubApply>()
                    .eq(ClubApply::getClubId, club.getId())
                    .eq(ClubApply::getStatus, ClubApplyStatus.PENDING));
            vo.setPendingApplyCount(pending == null ? 0L : pending);
        }
        return vo;
    }

    /**
     * 入社申请转 VO（带社团名与学生资料）
     */
    private ClubApplyVO toApplyVO(ClubApply apply) {
        ClubApplyVO vo = new ClubApplyVO();
        vo.setId(apply.getId());
        vo.setClubId(apply.getClubId());
        vo.setUserId(apply.getUserId());
        vo.setStatus(apply.getStatus());
        vo.setStatusText(ClubApplyVO.statusText(apply.getStatus()));
        vo.setApplyRemark(apply.getApplyRemark());
        vo.setAuditTime(apply.getAuditTime());
        vo.setAuditRemark(apply.getAuditRemark());
        vo.setCreateTime(apply.getCreateTime());

        if (apply.getClubId() != null) {
            Club club = clubMapper.selectById(apply.getClubId());
            if (club != null) {
                vo.setClubName(club.getName());
            }
        }
        if (apply.getUserId() != null) {
            SysUser user = userMapper.selectById(apply.getUserId());
            if (user != null) {
                vo.setRealName(user.getRealName());
                vo.setUsername(user.getUsername());
                vo.setStudentNo(user.getStudentNo());
                vo.setCollege(user.getCollege());
            }
        }
        return vo;
    }

    /**
     * 申请说明截断（不超过 200 字）
     */
    private static String trimRemark(String remark) {
        if (!StringUtils.hasText(remark)) {
            return null;
        }
        String text = remark.trim();
        return text.length() > 200 ? text.substring(0, 200) : text;
    }
}
