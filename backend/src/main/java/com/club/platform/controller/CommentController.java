package com.club.platform.controller;

import com.club.platform.common.PageResult;
import com.club.platform.common.Result;
import com.club.platform.constant.RoleCode;
import com.club.platform.dto.CommentReplyDTO;
import com.club.platform.dto.CommentSaveDTO;
import com.club.platform.security.annotation.OperationLog;
import com.club.platform.security.annotation.RequireRole;
import com.club.platform.service.CommentService;
import com.club.platform.vo.CommentVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 活动评价接口
 */
@RestController
@RequestMapping("/api/comment")
@RequiredArgsConstructor
public class CommentController {

    private final CommentService commentService;

    /**
     * 发布评价（需已签到且活动结束）
     */
    @PostMapping("/{activityId}")
    @OperationLog(module = "评价管理", value = "发布评价")
    public Result<Long> save(@PathVariable Long activityId,
                             @RequestBody @Valid CommentSaveDTO dto) {
        return Result.success("评价成功", commentService.save(activityId, dto));
    }

    /**
     * 负责人回复评价
     */
    @PostMapping("/{commentId}/reply")
    @RequireRole({RoleCode.LEADER, RoleCode.ADMIN})
    @OperationLog(module = "评价管理", value = "回复评价")
    public Result<Void> reply(@PathVariable Long commentId,
                              @RequestBody @Valid CommentReplyDTO dto) {
        commentService.reply(commentId, dto);
        return Result.success("回复成功", null);
    }

    /**
     * 删除评价（本人或管理员）
     */
    @DeleteMapping("/{commentId}")
    @OperationLog(module = "评价管理", value = "删除评价")
    public Result<Void> delete(@PathVariable Long commentId) {
        commentService.delete(commentId);
        return Result.success("删除成功", null);
    }

    /**
     * 某活动的评价列表（登录后可看）
     */
    @GetMapping("/activity/{activityId}")
    public Result<PageResult<CommentVO>> byActivity(@PathVariable Long activityId,
                                                    @RequestParam(defaultValue = "1") int current,
                                                    @RequestParam(defaultValue = "10") int size) {
        return Result.success(commentService.pageByActivity(activityId, current, size));
    }

    /**
     * 我的评价
     */
    @GetMapping("/my")
    public Result<PageResult<CommentVO>> my(@RequestParam(defaultValue = "1") int current,
                                            @RequestParam(defaultValue = "10") int size) {
        return Result.success(commentService.myComments(current, size));
    }

    /**
     * 评价管理（管理员）
     */
    @GetMapping("/page")
    @RequireRole(RoleCode.ADMIN)
    public Result<PageResult<CommentVO>> page(@RequestParam(required = false) Long activityId,
                                              @RequestParam(required = false) Integer score,
                                              @RequestParam(required = false) String keyword,
                                              @RequestParam(defaultValue = "1") int current,
                                              @RequestParam(defaultValue = "10") int size) {
        return Result.success(commentService.pageAll(activityId, score, keyword, current, size));
    }
}
