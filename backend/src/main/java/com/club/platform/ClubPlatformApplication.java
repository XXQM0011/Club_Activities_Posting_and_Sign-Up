package com.club.platform;

import com.club.platform.service.CacheService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 高校社团活动发布与报名平台 启动类
 */
@Slf4j
@SpringBootApplication
@MapperScan("com.club.platform.mapper")
@EnableScheduling
@RequiredArgsConstructor
public class ClubPlatformApplication {

    private final CacheService cacheService;

    public static void main(String[] args) {
        SpringApplication.run(ClubPlatformApplication.class, args);
    }

    /**
     * 启动完成后探测一次 Redis
     * <p>Redis 在项目里是可选加速层：探测失败只打一条警告并把缓存服务切成降级模式，
     * 不影响启动。启动时主动探一次，比等第一个请求进来才发现连不上更直观，
     * 也能让 /api/health 里的 redis 字段从进程刚起来就是准确值。</p>
     */
    @Bean
    public ApplicationRunner redisProbeRunner() {
        return args -> {
            boolean ok = cacheService.probe();
            log.info("启动自检：Redis {}", ok ? "可用，缓存已启用" : "不可用，已降级为纯数据库模式");
        };
    }
}