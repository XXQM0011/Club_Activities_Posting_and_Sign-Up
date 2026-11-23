package com.club.platform.controller;

import com.club.platform.common.Result;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 健康检查（用于启动验证与运维探活）
 */
@RestController
@RequestMapping("/api")
public class HealthController {

    /**
     * 服务健康检查
     */
    @GetMapping("/health")
    public Result<Map<String, Object>> health() {
        return Result.success(Map.of(
                "status", "UP",
                "application", "club-platform",
                "time", LocalDateTime.now().toString()
        ));
    }
}
