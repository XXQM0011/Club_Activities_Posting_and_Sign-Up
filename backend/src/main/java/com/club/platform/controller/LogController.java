package com.club.platform.controller;

import com.club.platform.common.PageResult;
import com.club.platform.common.Result;
import com.club.platform.constant.RoleCode;
import com.club.platform.security.annotation.RequireRole;
import com.club.platform.service.LogService;
import com.club.platform.vo.OperationLogVO;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;

/**
 * 操作日志接口（管理员）
 */
@RestController
@RequestMapping("/api/log")
@RequiredArgsConstructor
public class LogController {

    private final LogService logService;

    /**
     * 操作日志分页查询
     */
    @GetMapping("/page")
    @RequireRole(RoleCode.ADMIN)
    public Result<PageResult<OperationLogVO>> page(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String module,
            @RequestParam(required = false) Integer success,
            @RequestParam(required = false)
            @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime start,
            @RequestParam(required = false)
            @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime end,
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "10") long size) {
        return Result.success(logService.page(keyword, module, success, start, end, current, size));
    }

    /**
     * 清理指定天数之前的日志
     */
    @DeleteMapping("/clean")
    @RequireRole(RoleCode.ADMIN)
    public Result<Long> clean(@RequestParam(defaultValue = "30") int days) {
        long rows = logService.clean(days);
        return Result.success("已清理 " + rows + " 条日志", rows);
    }
}
