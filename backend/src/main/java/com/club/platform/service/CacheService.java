package com.club.platform.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

/**
 * 缓存服务（Redis 可降级）
 * <p>启动时 REDIS_AVAILABLE 由 {@link #probe()} 探测；不可用时所有方法直接跳过，
 * 业务代码无需感知，功能完全依赖数据库，仅失去性能优化。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CacheService {

    private final StringRedisTemplate redisTemplate;

    /** Redis 是否可用（volatile 保证可见性） */
    private volatile boolean available = true;

    /** 探测失败后是否已打印过警告，避免刷屏 */
    private volatile boolean warned = false;

    /**
     * 探测 Redis 可用性
     */
    public boolean probe() {
        try {
            redisTemplate.execute((org.springframework.data.redis.core.RedisCallback<String>) conn -> {
                conn.ping();
                return "PONG";
            });
            available = true;
            return true;
        } catch (Exception e) {
            available = false;
            warnOnce(e);
            return false;
        }
    }

    public boolean isAvailable() {
        return available;
    }

    /**
     * 浏览量 +1（Redis 累加，定时回写；不可用时返回 -1 表示需直接落库）
     */
    public long incrViewCount(Long activityId) {
        if (!available) {
            return -1;
        }
        try {
            String key = "activity:view:" + activityId;
            Long value = redisTemplate.opsForValue().increment(key);
            redisTemplate.expire(key, Duration.ofHours(24));
            return value == null ? -1 : value;
        } catch (Exception e) {
            degrade(e);
            return -1;
        }
    }

    /**
     * 读取累加的浏览量
     */
    public long getViewCount(Long activityId) {
        if (!available) {
            return -1;
        }
        try {
            String value = redisTemplate.opsForValue().get("activity:view:" + activityId);
            return value == null ? -1 : Long.parseLong(value);
        } catch (Exception e) {
            degrade(e);
            return -1;
        }
    }

    /**
     * 清除累加计数（回写数据库后调用）
     */
    public void clearViewCount(Long activityId) {
        if (!available) {
            return;
        }
        try {
            redisTemplate.delete("activity:view:" + activityId);
        } catch (Exception e) {
            degrade(e);
        }
    }

    /**
     * 通用 get
     */
    public String get(String key) {
        if (!available) {
            return null;
        }
        try {
            return redisTemplate.opsForValue().get(key);
        } catch (Exception e) {
            degrade(e);
            return null;
        }
    }

    /**
     * 通用 set（带过期秒数）
     */
    public void set(String key, String value, long seconds) {
        if (!available) {
            return;
        }
        try {
            redisTemplate.opsForValue().set(key, value, Duration.ofSeconds(seconds));
        } catch (Exception e) {
            degrade(e);
        }
    }

    /**
     * 通用 delete
     */
    public void delete(String key) {
        if (!available) {
            return;
        }
        try {
            redisTemplate.delete(key);
        } catch (Exception e) {
            degrade(e);
        }
    }

    private void degrade(Exception e) {
        available = false;
        warnOnce(e);
    }

    private void warnOnce(Exception e) {
        if (!warned) {
            warned = true;
            log.warn("Redis 不可用，已自动降级为纯数据库模式（功能不受影响，仅性能略降）：{}", e.getMessage());
        }
    }
}
