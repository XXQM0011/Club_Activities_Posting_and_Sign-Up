package com.club.platform.controller;

import com.club.platform.common.Result;
import com.club.platform.service.CacheService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 健康检查（用于启动验证与运维探活）
 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class HealthController {

    private final CacheService cacheService;

    /**
     * 服务健康检查
     * <p>刻意不查数据库：启动脚本用这个接口判断端口是否就绪，查库会让探活变慢、
     * 并且数据库恢复瞬间会被误判成服务没起来。数据库与登录的可用性由脚本里
     * 额外的「真实登录」步骤兜底。</p>
     * <p>redis 字段反映缓存层当前状态：UP 表示可用，DEGRADED 表示已降到纯数据库模式。</p>
     */
    @GetMapping("/health")
    public Result<Map<String, Object>> health() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("status", "UP");
        data.put("application", "club-platform");
        data.put("time", LocalDateTime.now().toString());
        boolean redisOk = cacheService.isAvailable();
        data.put("redis", redisOk ? "UP" : "DEGRADED");
        data.put("cacheMode", redisOk ? "redis" : "database-only");
        return Result.success(data);
    }
}