package com.club.platform.controller;

import com.club.platform.common.Result;
import com.club.platform.constant.RoleCode;
import com.club.platform.security.annotation.RequireRole;
import com.club.platform.service.StatService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 统计分析接口
 * <p>管理员数据看板与负责人活动统计共用，按角色控制数据范围。</p>
 */
@RestController
@RequestMapping("/api/stat")
@RequiredArgsConstructor
public class StatController {

    private final StatService statService;

    /**
     * 总览数据
     */
    @GetMapping("/overview")
    @RequireRole({RoleCode.ADMIN, RoleCode.LEADER})
    public Result<Map<String, Object>> overview() {
        return Result.success(statService.overview());
    }

    /**
     * 活动趋势
     */
    @GetMapping("/activity-trend")
    @RequireRole({RoleCode.ADMIN, RoleCode.LEADER})
    public Result<List<Map<String, Object>>> activityTrend(@RequestParam(defaultValue = "7") int days) {
        return Result.success(statService.activityTrend(days));
    }

    /**
     * 报名趋势
     */
    @GetMapping("/signup-trend")
    @RequireRole({RoleCode.ADMIN, RoleCode.LEADER})
    public Result<List<Map<String, Object>>> signupTrend(@RequestParam(defaultValue = "7") int days) {
        return Result.success(statService.signupTrend(days));
    }

    /**
     * 活动分类分布
     */
    @GetMapping("/category")
    @RequireRole({RoleCode.ADMIN, RoleCode.LEADER})
    public Result<List<Map<String, Object>>> category() {
        return Result.success(statService.categoryDistribution());
    }

    /**
     * 社团活跃度排行
     */
    @GetMapping("/club-ranking")
    @RequireRole({RoleCode.ADMIN, RoleCode.LEADER})
    public Result<List<Map<String, Object>>> clubRanking(@RequestParam(defaultValue = "5") int limit) {
        return Result.success(statService.clubRanking(limit));
    }

    /**
     * 热门活动
     */
    @GetMapping("/hot")
    @RequireRole({RoleCode.ADMIN, RoleCode.LEADER})
    public Result<List<Map<String, Object>>> hot(@RequestParam(defaultValue = "5") int limit) {
        return Result.success(statService.hotActivities(limit));
    }

    /**
     * 活动状态分布
     */
    @GetMapping("/status")
    @RequireRole({RoleCode.ADMIN, RoleCode.LEADER})
    public Result<List<Map<String, Object>>> status() {
        return Result.success(statService.statusDistribution());
    }

    /**
     * 签到率统计
     */
    @GetMapping("/checkin-rate")
    @RequireRole({RoleCode.ADMIN, RoleCode.LEADER})
    public Result<List<Map<String, Object>>> checkinRate(@RequestParam(defaultValue = "5") int limit) {
        return Result.success(statService.checkinRate(limit));
    }

    /**
     * 工作台聚合数据（一次请求返回全部）
     */
    @GetMapping("/dashboard")
    @RequireRole({RoleCode.ADMIN, RoleCode.LEADER})
    public Result<Map<String, Object>> dashboard() {
        return Result.success(statService.dashboard());
    }
}
