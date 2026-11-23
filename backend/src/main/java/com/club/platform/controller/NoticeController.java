package com.club.platform.controller;

import com.club.platform.common.PageResult;
import com.club.platform.common.Result;
import com.club.platform.constant.RoleCode;
import com.club.platform.dto.NoticeQueryDTO;
import com.club.platform.dto.NoticeSaveDTO;
import com.club.platform.security.annotation.OperationLog;
import com.club.platform.security.annotation.RequireRole;
import com.club.platform.service.NoticeService;
import com.club.platform.vo.NoticeVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 公告接口
 */
@RestController
@RequestMapping("/api/notice")
@RequiredArgsConstructor
public class NoticeController {

    private final NoticeService noticeService;

    /**
     * 公告分页列表
     */
    @GetMapping("/page")
    public Result<PageResult<NoticeVO>> page(NoticeQueryDTO query) {
        return Result.success(noticeService.page(query));
    }

    /**
     * 最新公告（首页展示）
     */
    @GetMapping("/latest")
    public Result<List<NoticeVO>> latest(@RequestParam(defaultValue = "5") int limit) {
        return Result.success(noticeService.latest(limit));
    }

    /**
     * 公告详情
     */
    @GetMapping("/{id}")
    public Result<NoticeVO> detail(@PathVariable Long id) {
        return Result.success(noticeService.detail(id));
    }

    /**
     * 新增/编辑公告
     */
    @PostMapping
    @RequireRole({RoleCode.ADMIN, RoleCode.LEADER})
    @OperationLog(module = "公告管理", value = "保存公告")
    public Result<Long> save(@RequestBody @Valid NoticeSaveDTO dto) {
        return Result.success("保存成功", noticeService.save(dto));
    }

    /**
     * 删除公告
     */
    @DeleteMapping("/{id}")
    @RequireRole({RoleCode.ADMIN, RoleCode.LEADER})
    @OperationLog(module = "公告管理", value = "删除公告")
    public Result<Void> delete(@PathVariable Long id) {
        noticeService.delete(id);
        return Result.success("删除成功", null);
    }
}
