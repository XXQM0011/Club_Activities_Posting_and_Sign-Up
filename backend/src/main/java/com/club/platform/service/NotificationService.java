package com.club.platform.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.club.platform.common.BusinessException;
import com.club.platform.common.PageResult;
import com.club.platform.common.ResultCode;
import com.club.platform.constant.NoticeCategory;
import com.club.platform.constant.RoleCode;
import com.club.platform.dto.NotificationQueryDTO;
import com.club.platform.entity.Club;
import com.club.platform.entity.SysRole;
import com.club.platform.entity.SysUser;
import com.club.platform.entity.SysUserRole;
import com.club.platform.entity.UserNotice;
import com.club.platform.mapper.ClubMapper;
import com.club.platform.mapper.SysRoleMapper;
import com.club.platform.mapper.SysUserMapper;
import com.club.platform.mapper.SysUserRoleMapper;
import com.club.platform.mapper.UserNoticeMapper;
import com.club.platform.security.LoginUser;
import com.club.platform.security.UserContext;
import com.club.platform.vo.NoticeCategoryVO;
import com.club.platform.vo.NotificationVO;
import com.club.platform.vo.UnreadCountVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 站内通知服务
 * <p><b>设计原则：通知永远不能影响主业务。</b>所有推送方法内部 try/catch 吞掉异常并打
 * {@code log.warn}，即使通知表写失败、用户表查失败，报名/审核等主流程也照常提交。</p>
 * <p><b>不开启独立事务。</b>推送方法不加 {@code @Transactional}，跟随调用方的事务一起
 * 执行（没有外层事务时每条 insert 自动提交）。曾经试过 {@code REQUIRES_NEW}，看似更"隔离"，
 * 实际会挂起外层事务并额外占用一个连接 —— 一次主业务操作要占 2 个 Hikari 连接，
 * 20~40 并发压测时直接把连接池打满（{@code Connection is not available, request timed out}），
 * 连带主业务一起失败，与"通知绝不影响主业务"的初衷正好相反。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {

    /** 摘要最大长度，超出截断 */
    private static final int SUMMARY_MAX_LENGTH = 120;

    private final UserNoticeMapper noticeMapper;
    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final ClubMapper clubMapper;

    // ==================== 推送（写） ====================

    /**
     * 给单个用户推送一条通知
     */
    public void push(Long userId, int category, String bizType, String title,
                     String content, String linkType, Long linkId) {
        if (userId == null) {
            return;
        }
        try {
            UserNotice notice = new UserNotice();
            notice.setUserId(userId);
            notice.setCategory(category);
            notice.setBizType(bizType);
            notice.setTitle(trim(title, 150));
            notice.setContent(trim(content, 500));
            notice.setLinkType(linkType);
            notice.setLinkId(linkId);
            notice.setIsRead(0);
            noticeMapper.insert(notice);
        } catch (Exception e) {
            log.warn("推送站内通知失败 userId={} bizType={} title={}：{}", userId, bizType, title, e.getMessage());
        }
    }

    /**
     * 批量推送给指定用户列表（一次组装，循环 insert；量级 < 300 可接受）
     */
    public void pushUsers(Collection<Long> userIds, int category, String bizType, String title,
                          String content, String linkType, Long linkId) {
        if (userIds == null || userIds.isEmpty()) {
            return;
        }
        try {
            for (Long userId : userIds) {
                if (userId == null) {
                    continue;
                }
                UserNotice notice = new UserNotice();
                notice.setUserId(userId);
                notice.setCategory(category);
                notice.setBizType(bizType);
                notice.setTitle(trim(title, 150));
                notice.setContent(trim(content, 500));
                notice.setLinkType(linkType);
                notice.setLinkId(linkId);
                notice.setIsRead(0);
                noticeMapper.insert(notice);
            }
        } catch (Exception e) {
            log.warn("批量推送站内通知失败 bizType={} 人数={}：{}", bizType,
                    userIds.size(), e.getMessage());
        }
    }

    /**
     * 推送给全部启用用户（系统公告）
     * <p>一次 selectList 拿 userId 列表，避免 N+1 查询。</p>
     */
    public void pushAll(int category, String bizType, String title,
                        String content, String linkType, Long linkId) {
        try {
            List<Long> userIds = userMapper.selectList(new LambdaQueryWrapper<SysUser>()
                            .select(SysUser::getId)
                            .eq(SysUser::getStatus, 1))
                    .stream().map(SysUser::getId).collect(Collectors.toList());
            pushUsers(userIds, category, bizType, title, content, linkType, linkId);
        } catch (Exception e) {
            log.warn("全量推送站内通知失败 bizType={} title={}：{}", bizType, title, e.getMessage());
        }
    }

    /**
     * 推送给全部管理员
     */
    public void pushAdmins(int category, String bizType, String title,
                           String content, String linkType, Long linkId) {
        try {
            List<Long> userIds = adminUserIds();
            pushUsers(userIds, category, bizType, title, content, linkType, linkId);
        } catch (Exception e) {
            log.warn("推送管理员站内通知失败 bizType={} title={}：{}", bizType, title, e.getMessage());
        }
    }

    /**
     * 推送给某社团的负责人（{@code club.president_id}）
     */
    public void pushClubLeader(Long clubId, int category, String bizType, String title,
                               String content, String linkType, Long linkId) {
        try {
            if (clubId == null) {
                return;
            }
            Club club = clubMapper.selectById(clubId);
            if (club == null || club.getPresidentId() == null) {
                return;
            }
            pushUsers(List.of(club.getPresidentId()), category, bizType, title, content, linkType, linkId);
        } catch (Exception e) {
            log.warn("推送社团负责人站内通知失败 clubId={} bizType={}：{}", clubId, bizType, e.getMessage());
        }
    }

    /**
     * 推送给活动负责人：优先 {@code activity.leader_id}，为空回退 {@code club.president_id}
     */
    public void pushActivityLeader(Long leaderId, Long clubId, int category, String bizType, String title,
                                   String content, String linkType, Long linkId) {
        try {
            Long target = leaderId;
            if (target == null && clubId != null) {
                Club club = clubMapper.selectById(clubId);
                if (club != null) {
                    target = club.getPresidentId();
                }
            }
            if (target == null) {
                return;
            }
            pushUsers(List.of(target), category, bizType, title, content, linkType, linkId);
        } catch (Exception e) {
            log.warn("推送活动负责人站内通知失败 leaderId={} clubId={} bizType={}：{}",
                    leaderId, clubId, bizType, e.getMessage());
        }
    }

    // ==================== 查询（读） ====================

    /**
     * 我的通知分页
     */
    public PageResult<NotificationVO> page(NotificationQueryDTO query) {
        Long userId = UserContext.getUserId();
        checkCategoryVisible(query.getCategory());
        long current = query.getCurrent() == null || query.getCurrent() < 1 ? 1 : query.getCurrent();
        long size = query.getSize() == null || query.getSize() < 1 ? 10 : query.getSize();

        LambdaQueryWrapper<UserNotice> wrapper = new LambdaQueryWrapper<UserNotice>()
                .eq(UserNotice::getUserId, userId)
                .eq(query.getCategory() != null, UserNotice::getCategory, query.getCategory())
                .eq(query.getIsRead() != null, UserNotice::getIsRead, query.getIsRead())
                .like(StringUtils.hasText(query.getKeyword()), UserNotice::getTitle, query.getKeyword())
                .orderByDesc(UserNotice::getCreateTime)
                .orderByDesc(UserNotice::getId);

        Page<UserNotice> page = noticeMapper.selectPage(new Page<>(current, size), wrapper);
        List<NotificationVO> vos = page.getRecords().stream().map(this::toVO).collect(Collectors.toList());
        return PageResult.of(vos, page.getTotal(), page.getCurrent(), page.getSize());
    }

    /**
     * 我的未读数（总数 + 分类拆分）
     */
    public UnreadCountVO unreadCount() {
        Long userId = UserContext.getUserId();
        List<UserNotice> unread = noticeMapper.selectList(new LambdaQueryWrapper<UserNotice>()
                .select(UserNotice::getId, UserNotice::getCategory)
                .eq(UserNotice::getUserId, userId)
                .eq(UserNotice::getIsRead, 0));
        long school = 0, club = 0, activity = 0, manage = 0;
        for (UserNotice n : unread) {
            Integer category = n.getCategory();
            if (category == null) {
                continue;
            }
            switch (category) {
                case NoticeCategory.SCHOOL -> school++;
                case NoticeCategory.CLUB -> club++;
                case NoticeCategory.ACTIVITY -> activity++;
                case NoticeCategory.MANAGE -> manage++;
                default -> {
                    // 未知分类不计入
                }
            }
        }
        return UnreadCountVO.of(unread.size(), school, club, activity, manage);
    }

    /**
     * 我的最新未读通知（首页弹窗用）
     */
    public List<NotificationVO> latestUnread(Integer limit) {
        Long userId = UserContext.getUserId();
        int realLimit = limit == null || limit <= 0 ? 5 : Math.min(limit, 20);
        List<UserNotice> list = noticeMapper.selectList(new LambdaQueryWrapper<UserNotice>()
                .eq(UserNotice::getUserId, userId)
                .eq(UserNotice::getIsRead, 0)
                .orderByDesc(UserNotice::getCreateTime)
                .orderByDesc(UserNotice::getId)
                .last("LIMIT " + realLimit));
        return list.stream().map(this::toVO).collect(Collectors.toList());
    }

    /**
     * 标记单条已读（只能标自己的）
     */
    @Transactional(rollbackFor = Exception.class)
    public void markRead(Long id) {
        Long userId = UserContext.getUserId();
        UserNotice notice = noticeMapper.selectById(id);
        if (notice == null || !Objects.equals(notice.getUserId(), userId)) {
            throw new BusinessException(ResultCode.NOT_FOUND, "通知不存在");
        }
        if (notice.getIsRead() != null && notice.getIsRead() == 1) {
            return;
        }
        UserNotice update = new UserNotice();
        update.setId(id);
        update.setIsRead(1);
        update.setReadTime(LocalDateTime.now());
        noticeMapper.updateById(update);
    }

    /**
     * 全部标为已读（可按分类）
     *
     * @return 受影响条数
     */
    @Transactional(rollbackFor = Exception.class)
    public Integer readAll(Integer category) {
        Long userId = UserContext.getUserId();
        checkCategoryVisible(category);
        LambdaUpdateWrapper<UserNotice> wrapper = new LambdaUpdateWrapper<UserNotice>()
                .eq(UserNotice::getUserId, userId)
                .eq(UserNotice::getIsRead, 0)
                .eq(category != null, UserNotice::getCategory, category)
                .set(UserNotice::getIsRead, 1)
                .set(UserNotice::getReadTime, LocalDateTime.now());
        return noticeMapper.update(null, wrapper);
    }

    /**
     * 通知分类列表（前端 tab）
     */
    public List<NoticeCategoryVO> categories() {
        return NoticeCategory.all().stream()
                .map(code -> NoticeCategoryVO.of(code, NoticeCategory.text(code),
                        NoticeCategory.desc(code), NoticeCategory.roles(code)))
                .collect(Collectors.toList());
    }

    // ==================== 内部方法 ====================

    /**
     * 校验当前用户是否有权访问该通知分类
     * <p>管理通知只对管理员与负责人有意义，学生直接查该分类返回 403，
     * 避免前端 tab 隐藏了但接口仍可越权拉取。</p>
     */
    private void checkCategoryVisible(Integer category) {
        if (category == null) {
            return;
        }
        List<String> roles = NoticeCategory.roles(category);
        if (roles.isEmpty()) {
            return;
        }
        LoginUser user = UserContext.require();
        for (String role : roles) {
            if (user.hasRole(role)) {
                return;
            }
        }
        throw new BusinessException(ResultCode.FORBIDDEN);
    }

    /**
     * 查询全部启用状态的 ADMIN 用户ID
     */
    private List<Long> adminUserIds() {
        SysRole adminRole = roleMapper.selectOne(new LambdaQueryWrapper<SysRole>()
                .eq(SysRole::getRoleCode, RoleCode.ADMIN));
        if (adminRole == null) {
            return List.of();
        }
        List<Long> userIds = userRoleMapper.selectList(new LambdaQueryWrapper<SysUserRole>()
                        .select(SysUserRole::getUserId)
                        .eq(SysUserRole::getRoleId, adminRole.getId()))
                .stream().map(SysUserRole::getUserId).distinct().collect(Collectors.toList());
        if (userIds.isEmpty()) {
            return List.of();
        }
        return userMapper.selectList(new LambdaQueryWrapper<SysUser>()
                        .select(SysUser::getId)
                        .in(SysUser::getId, userIds)
                        .eq(SysUser::getStatus, 1))
                .stream().map(SysUser::getId).collect(Collectors.toList());
    }

    private NotificationVO toVO(UserNotice notice) {
        NotificationVO vo = new NotificationVO();
        vo.setId(notice.getId());
        vo.setCategory(notice.getCategory());
        vo.setCategoryText(notice.getCategory() == null ? null : NoticeCategory.text(notice.getCategory()));
        vo.setBizType(notice.getBizType());
        vo.setTitle(notice.getTitle());
        vo.setContent(notice.getContent());
        vo.setLinkType(notice.getLinkType());
        vo.setLinkId(notice.getLinkId());
        vo.setIsRead(notice.getIsRead());
        vo.setCreateTime(notice.getCreateTime());
        return vo;
    }

    /**
     * 去 HTML 标签并截断，用于公告摘要
     */
    public static String plainSummary(String html, int maxLength) {
        if (html == null) {
            return null;
        }
        String text = html.replaceAll("<[^>]+>", "")
                .replace("&nbsp;", " ")
                .replaceAll("\\s+", " ")
                .trim();
        if (text.length() > maxLength) {
            text = text.substring(0, maxLength);
        }
        return text;
    }

    private static String trim(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        return value.length() > maxLength ? value.substring(0, maxLength) : value;
    }
}
