package com.club.platform;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 高校社团活动发布与报名平台 启动类
 */
@SpringBootApplication
@MapperScan("com.club.platform.mapper")
@EnableScheduling
public class ClubPlatformApplication {

    public static void main(String[] args) {
        SpringApplication.run(ClubPlatformApplication.class, args);
    }
}
