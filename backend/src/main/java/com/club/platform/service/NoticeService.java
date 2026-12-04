package com.club.platform.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.club.platform.common.BusinessException;
import com.club.platform.common.PageResult;
import com.club.platform.common.ResultCode;
import com.club.platform.constant.NoticeBizType;
import com.club.platform.constant.NoticeCategory;
import com.club.platform.constant.NoticeConst;
import com.club.platform.constant.NoticeLinkType;
import com.club.platform.constant.RoleCode;
import com.club.platform.dto.NoticeQueryDTO;
import com.club.platform.dto.NoticeSaveDTO;
import com.club.platform.entity.Club;
import com.club.platform.entity.Notice;
import com.club.platform.entity.SysUser;
import com.club.platform.mapper.ClubMapper;
import com.club.platform.mapper.NoticeMapper;
import com.club.platform.mapper.SysUserMapper;
import com.club.platform.security.LoginUser;
import com.club.platform.security.UserContext;
import com.club.platform.vo.NoticeVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 公告服务
 * <p>系统公告（type=1）由管理员发布；社团通知（type=2）由该社团负责人发布。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NoticeService {

    private final NoticeMapper noticeMapper;
    private final SysUserMapper userMapper;
    private final ClubMapper clubMapper;
    private final ClubService clubService;
    private final CacheService cacheService;
    private final NotificationService notificationService;

    /**
     * 新增/编辑公告
     */
    @Transactional(rollbackFor = Exception.class)
    public Long save(NoticeSaveDTO dto) {
        LoginUser current = UserContext.require();
        int type = dto.getType() == null ? NoticeConst.TYPE_SYSTEM : dto.getType();

        if (type == NoticeConst.TYPE_SYSTEM) {
            if (!current.isAdmin()) {
                throw new BusinessException(ResultCode.FORBIDDEN, "仅管理员可以发布系统公告");
            }
        } else {
            if (dto.getClubId() == null) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "社团通知必须指定所属社团");
            }
            clubService.assertLeader(dto.getClubId());
        }

        int status = dto.getStatus() == null ? NoticeConst.STATUS_PUBLISHED : dto.getStatus();

        Notice notice = new Notice();
        notice.setTitle(dto.getTitle().trim());
        notice.setContent(dto.getContent());
        notice.setType(type);
        notice.setClubId(type == NoticeConst.TYPE_SYSTEM ? null : dto.getClubId());
        notice.setPublisherId(current.getUserId());
        notice.setIsTop(dto.getIsTop() == null ? 0 : dto.getIsTop());
        notice.setStatus(status);
        notice.setViewCount(0);
        if (status == NoticeConst.STATUS_PUBLISHED) {
            notice.setPublishTime(LocalDateTime.now());
        }

        if (dto.getId() == null) {
            noticeMapper.insert(notice);
            log.info("公告新增 id={} title={}", notice.getId(), notice.getTitle());
            // 新建即发布：给全部启用用户推送站内通知
            pushSystemNotice(notice);
            return notice.getId();
        }

        Notice exist = noticeMapper.selectById(dto.getId());
        if (exist == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "公告不存在");
        }
        // 仅发布者本人或管理员可编辑
        if (!current.isAdmin() && !Objects.equals(exist.getPublisherId(), current.getUserId())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "只能编辑自己发布的公告");
        }
        notice.setId(dto.getId());
        if (exist.getPublishTime() != null) {
            notice.setPublishTime(exist.getPublishTime());
        } else if (status == NoticeConst.STATUS_PUBLISHED) {
            notice.setPublishTime(LocalDateTime.now());
        }
        noticeMapper.updateById(notice);
        log.info("公告更新 id={}", dto.getId());
        // 从「非发布」变为「已发布」时推送（重复保存不重复推）
        boolean justPublished = status == NoticeConst.STATUS_PUBLISHED
                && !Objects.equals(exist.getStatus(), NoticeConst.STATUS_PUBLISHED);
        if (justPublished) {
            pushSystemNotice(notice);
        }
        return dto.getId();
    }

    /**
     * 系统公告发布后给全部启用用户推送站内通知
     * <p>推送失败只记警告，绝不影响公告本身的发布。</p>
     */
    private void pushSystemNotice(Notice notice) {
        if (notice == null || notice.getType() == null
                || notice.getType() != NoticeConst.TYPE_SYSTEM
                || notice.getStatus() == null
                || notice.getStatus() != NoticeConst.STATUS_PUBLISHED) {
            return;
        }
        try {
            String summary = NotificationService.plainSummary(notice.getContent(), 120);
            notificationService.pushAll(NoticeCategory.SCHOOL, NoticeBizType.SYSTEM_NOTICE,
                    notice.getTitle(), summary,
                    NoticeLinkType.NOTICE, notice.getId());
        } catch (Exception e) {
            log.warn("系统公告推送站内通知失败 id={}：{}", notice.getId(), e.getMessage());
        }
    }

    /**
     * 删除公告
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        Notice notice = noticeMapper.selectById(id);
        if (notice == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "公告不存在");
        }
        LoginUser current = UserContext.require();
        if (!current.isAdmin() && !Objects.equals(notice.getPublisherId(), current.getUserId())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "只能删除自己发布的公告");
        }
        noticeMapper.deleteById(id);
    }

    /**
     * 列表查询
     */
    public PageResult<NoticeVO> page(NoticeQueryDTO query) {
        LambdaQueryWrapper<Notice> wrapper = new LambdaQueryWrapper<Notice>()
                .eq(query.getType() != null, Notice::getType, query.getType())
                .eq(query.getClubId() != null, Notice::getClubId, query.getClubId())
                .eq(query.getStatus() != null, Notice::getStatus, query.getStatus())
                .and(StringUtils.hasText(query.getKeyword()),
                        w -> w.like(Notice::getTitle, query.getKeyword())
                                .or().like(Notice::getContent, query.getKeyword()))
                .orderByDesc(Notice::getIsTop)
                .orderByDesc(Notice::getPublishTime)
                .orderByDesc(Notice::getCreateTime);

        // 非管理员/非负责人浏览时只看已发布
        LoginUser current = UserContext.get();
        boolean manager = current != null && (current.isAdmin() || current.hasRole(RoleCode.LEADER));
        if (!manager || query.getStatus() == null) {
            wrapper.eq(Notice::getStatus, NoticeConst.STATUS_PUBLISHED);
        }

        Page<Notice> page = new Page<>(query.getCurrent(), query.getSize());
        Page<Notice> result = noticeMapper.selectPage(page, wrapper);
        return PageResult.of(toVOList(result.getRecords(), false), result.getTotal(),
                result.getCurrent(), result.getSize());
    }

    /**
     * 公告详情（浏览数 +1）
     */
    public NoticeVO detail(Long id) {
        Notice notice = noticeMapper.selectById(id);
        if (notice == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "公告不存在");
        }
        noticeMapper.incrViewCount(id);
        notice.setViewCount(notice.getViewCount() == null ? 1 : notice.getViewCount() + 1);
        List<NoticeVO> vos = toVOList(List.of(notice), true);
        return vos.isEmpty() ? null : vos.get(0);
    }

    /**
     * 首页最新公告（已发布，取前 N 条）
     */
    public List<NoticeVO> latest(int limit) {
        List<Notice> notices = noticeMapper.selectList(new LambdaQueryWrapper<Notice>()
                .eq(Notice::getStatus, NoticeConst.STATUS_PUBLISHED)
                .orderByDesc(Notice::getIsTop)
                .orderByDesc(Notice::getPublishTime)
                .last("LIMIT " + Math.max(1, Math.min(limit, 20))));
        return toVOList(notices, false);
    }

    // ==================== 内部方法 ====================

    private List<NoticeVO> toVOList(List<Notice> notices, boolean withContent) {
        if (notices == null || notices.isEmpty()) {
            return List.of();
        }
        Set<Long> userIds = notices.stream().map(Notice::getPublisherId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Set<Long> clubIds = notices.stream().map(Notice::getClubId)
                .filter(Objects::nonNull).collect(Collectors.toSet());

        Map<Long, String> userMap = userIds.isEmpty() ? Map.of()
                : userMapper.selectByIds(userIds).stream()
                .collect(Collectors.toMap(SysUser::getId, SysUser::getRealName));
        Map<Long, String> clubMap = clubIds.isEmpty() ? Map.of()
                : clubMapper.selectByIds(clubIds).stream()
                .collect(Collectors.toMap(Club::getId, Club::getName));

        List<NoticeVO> vos = new ArrayList<>(notices.size());
        for (Notice n : notices) {
            NoticeVO vo = new NoticeVO();
            vo.setId(n.getId());
            vo.setTitle(n.getTitle());
            if (withContent) {
                vo.setContent(n.getContent());
            }
            vo.setType(n.getType());
            vo.setTypeText(n.getType() != null && n.getType() == NoticeConst.TYPE_CLUB ? "社团通知" : "系统公告");
            vo.setClubId(n.getClubId());
            vo.setClubName(n.getClubId() == null ? null : clubMap.get(n.getClubId()));
            vo.setPublisherId(n.getPublisherId());
            vo.setPublisherName(n.getPublisherId() == null ? null : userMap.get(n.getPublisherId()));
            vo.setIsTop(n.getIsTop());
            vo.setStatus(n.getStatus());
            vo.setViewCount(n.getViewCount());
            vo.setPublishTime(n.getPublishTime());
            vo.setCreateTime(n.getCreateTime());
            vos.add(vo);
        }
        return vos;
    }
}
