package com.club.platform.controller;

import com.club.platform.common.PageResult;
import com.club.platform.common.Result;
import com.club.platform.dto.NotificationQueryDTO;
import com.club.platform.service.NotificationService;
import com.club.platform.vo.NoticeCategoryVO;
import com.club.platform.vo.NotificationVO;
import com.club.platform.vo.UnreadCountVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 站内通知接口（通知中心）
 * <p>与 {@link NoticeController}（公告管理，/api/notice）区分：本控制器是「我的消息」。</p>
 */
@RestController
@RequestMapping("/api/notification")
@RequiredArgsConstructor
public class NoticeCenterController {

    private final NotificationService notificationService;

    /**
     * 我的通知分页
     */
    @GetMapping("/page")
    public Result<PageResult<NotificationVO>> page(NotificationQueryDTO query) {
        return Result.success(notificationService.page(query));
    }

    /**
     * 我的未读通知数（总数 + 分类拆分）
     */
    @GetMapping("/unread-count")
    public Result<UnreadCountVO> unreadCount() {
        return Result.success(notificationService.unreadCount());
    }

    /**
     * 我的最新未读通知（首页弹窗）
     */
    @GetMapping("/latest-unread")
    public Result<List<NotificationVO>> latestUnread(@RequestParam(required = false) Integer limit) {
        return Result.success(notificationService.latestUnread(limit));
    }

    /**
     * 标记单条通知已读
     */
    @PostMapping("/{id}/read")
    public Result<Void> markRead(@PathVariable Long id) {
        notificationService.markRead(id);
        return Result.success("已读", null);
    }

    /**
     * 全部标记已读（可按分类）
     */
    @PostMapping("/read-all")
    public Result<Integer> readAll(@RequestParam(required = false) Integer category) {
        return Result.success("已全部标记为已读", notificationService.readAll(category));
    }

    /**
     * 通知分类列表
     */
    @GetMapping("/categories")
    public Result<List<NoticeCategoryVO>> categories() {
        return Result.success(notificationService.categories());
    }
}
