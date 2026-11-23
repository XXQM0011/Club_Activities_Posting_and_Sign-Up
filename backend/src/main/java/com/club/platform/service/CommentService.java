package com.club.platform.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.club.platform.common.BusinessException;
import com.club.platform.common.PageResult;
import com.club.platform.common.ResultCode;
import com.club.platform.constant.ActivityStatus;
import com.club.platform.constant.RoleCode;
import com.club.platform.constant.SignupStatus;
import com.club.platform.dto.CommentReplyDTO;
import com.club.platform.dto.CommentSaveDTO;
import com.club.platform.entity.Activity;
import com.club.platform.entity.ActivityComment;
import com.club.platform.entity.ActivitySignup;
import com.club.platform.entity.SysUser;
import com.club.platform.mapper.ActivityCommentMapper;
import com.club.platform.mapper.ActivityMapper;
import com.club.platform.mapper.ActivitySignupMapper;
import com.club.platform.mapper.SysUserMapper;
import com.club.platform.security.LoginUser;
import com.club.platform.security.UserContext;
import com.club.platform.vo.CommentVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 活动评价服务
 * <p>发表评价的条件：该活动已结束，且当前用户已通过报名并完成签到。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CommentService {

    private final ActivityCommentMapper commentMapper;
    private final ActivityMapper activityMapper;
    private final ActivitySignupMapper signupMapper;
    private final SysUserMapper userMapper;
    private final ClubService clubService;
    private final CacheService cacheService;

    // ==================== 发表评价 ====================

    /**
     * 学生发表评价
     */
    @Transactional(rollbackFor = Exception.class)
    public Long save(Long activityId, CommentSaveDTO dto) {
        Long userId = UserContext.getUserId();

        Activity activity = activityMapper.selectById(activityId);
        if (activity == null) {
            throw new BusinessException(ResultCode.ACTIVITY_NOT_FOUND);
        }

        // 1. 活动必须已结束
        if (activity.getStatus() != ActivityStatus.FINISHED) {
            throw new BusinessException(ResultCode.COMMENT_NOT_ALLOWED,
                    "活动尚未结束，结束后才能评价");
        }

        // 2. 必须已通过报名
        ActivitySignup signup = signupMapper.selectApprovedSignup(activityId, userId);
        if (signup == null) {
            throw new BusinessException(ResultCode.COMMENT_NOT_ALLOWED, "仅报名成功的同学可以评价");
        }

        // 3. 必须已签到
        if (signup.getCheckinStatus() == null || signup.getCheckinStatus() != 1) {
            throw new BusinessException(ResultCode.COMMENT_NOT_ALLOWED, "完成签到后才能评价");
        }

        // 4. 不能重复评价（同一用户同一活动）
        Long exist = commentMapper.selectCount(new LambdaQueryWrapper<ActivityComment>()
                .eq(ActivityComment::getActivityId, activityId)
                .eq(ActivityComment::getUserId, userId));
        if (exist != null && exist > 0) {
            throw new BusinessException(ResultCode.COMMENT_ALREADY);
        }

        ActivityComment comment = new ActivityComment();
        comment.setActivityId(activityId);
        comment.setUserId(userId);
        comment.setScore(dto.getScore());
        comment.setContent(dto.getContent().trim());
        comment.setAnonymous(dto.getAnonymous() == null ? 0 : dto.getAnonymous());
        comment.setStatus(1);
        comment.setCreateTime(LocalDateTime.now());
        commentMapper.insert(comment);

        // 重算活动评分
        commentMapper.recalcScore(activityId);
        log.info("评价发布 activityId={} userId={} score={}", activityId, userId, dto.getScore());
        cacheService.evictStatsAfterCommit();
        return comment.getId();
    }

    /**
     * 负责人/管理员回复评价
     */
    @Transactional(rollbackFor = Exception.class)
    public void reply(Long commentId, CommentReplyDTO dto) {
        ActivityComment comment = commentMapper.selectById(commentId);
        if (comment == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "评价不存在");
        }
        Activity activity = activityMapper.selectById(comment.getActivityId());
        if (activity == null) {
            throw new BusinessException(ResultCode.ACTIVITY_NOT_FOUND);
        }
        clubService.assertLeader(activity.getClubId());

        ActivityComment update = new ActivityComment();
        update.setId(commentId);
        update.setReplyContent(dto.getReplyContent().trim());
        update.setReplyUserId(UserContext.getUserId());
        update.setReplyTime(LocalDateTime.now());
        commentMapper.updateById(update);
        log.info("评价回复 commentId={} replyUserId={}", commentId, UserContext.getUserId());
    }

    /**
     * 删除评价（管理员或评价本人）
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long commentId) {
        ActivityComment comment = commentMapper.selectById(commentId);
        if (comment == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "评价不存在");
        }
        Long userId = UserContext.getUserId();
        if (!Objects.equals(comment.getUserId(), userId) && !UserContext.isAdmin()) {
            throw new BusinessException(ResultCode.FORBIDDEN, "只能删除自己的评价");
        }
        commentMapper.deleteById(commentId);
        commentMapper.recalcScore(comment.getActivityId());
        cacheService.evictStatsAfterCommit();
    }

    // ==================== 查询 ====================

    /**
     * 某活动的评价列表（公开）
     */
    public PageResult<CommentVO> pageByActivity(Long activityId, int current, int size) {
        Page<ActivityComment> page = new Page<>(current, size);
        Page<ActivityComment> result = commentMapper.selectPage(page,
                new LambdaQueryWrapper<ActivityComment>()
                        .eq(ActivityComment::getActivityId, activityId)
                        .eq(ActivityComment::getStatus, 1)
                        .orderByDesc(ActivityComment::getCreateTime));
        return PageResult.of(toVOList(result.getRecords()), result.getTotal(),
                result.getCurrent(), result.getSize());
    }

    /**
     * 我的评价列表
     */
    public PageResult<CommentVO> myComments(int current, int size) {
        Long userId = UserContext.getUserId();
        Page<ActivityComment> page = new Page<>(current, size);
        Page<ActivityComment> result = commentMapper.selectPage(page,
                new LambdaQueryWrapper<ActivityComment>()
                        .eq(ActivityComment::getUserId, userId)
                        .orderByDesc(ActivityComment::getCreateTime));
        return PageResult.of(toVOList(result.getRecords()), result.getTotal(),
                result.getCurrent(), result.getSize());
    }

    /**
     * 评价管理列表（管理员）
     */
    public PageResult<CommentVO> pageAll(Long activityId, Integer score, String keyword,
                                         int current, int size) {
        LambdaQueryWrapper<ActivityComment> wrapper = new LambdaQueryWrapper<ActivityComment>()
                .eq(activityId != null, ActivityComment::getActivityId, activityId)
                .eq(score != null, ActivityComment::getScore, score)
                .like(keyword != null && !keyword.isBlank(), ActivityComment::getContent, keyword)
                .orderByDesc(ActivityComment::getCreateTime);
        Page<ActivityComment> page = new Page<>(current, size);
        Page<ActivityComment> result = commentMapper.selectPage(page, wrapper);
        return PageResult.of(toVOList(result.getRecords()), result.getTotal(),
                result.getCurrent(), result.getSize());
    }

    // ==================== 内部方法 ====================

    private List<CommentVO> toVOList(List<ActivityComment> comments) {
        if (comments == null || comments.isEmpty()) {
            return List.of();
        }
        Set<Long> activityIds = comments.stream().map(ActivityComment::getActivityId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Set<Long> userIds = comments.stream().map(ActivityComment::getUserId)
                .filter(Objects::nonNull).collect(Collectors.toSet());

        Map<Long, Activity> activityMap = activityIds.isEmpty() ? Map.of()
                : activityMapper.selectByIds(activityIds).stream()
                .collect(Collectors.toMap(Activity::getId, a -> a));
        Map<Long, SysUser> userMap = userIds.isEmpty() ? Map.of()
                : userMapper.selectByIds(userIds).stream()
                .collect(Collectors.toMap(SysUser::getId, u -> u));

        LoginUser current = UserContext.get();
        boolean canReply = current != null && (current.isAdmin() || current.hasRole(RoleCode.LEADER));

        List<CommentVO> vos = new ArrayList<>(comments.size());
        for (ActivityComment c : comments) {
            CommentVO vo = new CommentVO();
            vo.setId(c.getId());
            vo.setActivityId(c.getActivityId());
            vo.setUserId(c.getUserId());
            vo.setScore(c.getScore());
            vo.setContent(c.getContent());
            vo.setAnonymous(c.getAnonymous());
            vo.setReplyContent(c.getReplyContent());
            vo.setReplyTime(c.getReplyTime());
            vo.setCreateTime(c.getCreateTime());
            vo.setCanReply(canReply);

            Activity a = activityMap.get(c.getActivityId());
            if (a != null) {
                vo.setActivityTitle(a.getTitle());
            }

            SysUser u = userMap.get(c.getUserId());
            if (u != null) {
                if (c.getAnonymous() != null && c.getAnonymous() == 1) {
                    vo.setUserName("匿名同学");
                    vo.setAvatar(null);
                } else {
                    vo.setUserName(u.getRealName());
                    vo.setAvatar(u.getAvatar());
                }
            }
            vos.add(vo);
        }
        return vos;
    }
}
