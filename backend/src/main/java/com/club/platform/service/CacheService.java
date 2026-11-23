package com.club.platform.service;

import com.club.platform.constant.CacheKeys;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * 缓存服务（Redis 可降级）
 * <p>Redis 只是性能加速层，<b>不是</b>正确性依赖：所有方法在 Redis 不可用时
 * 静默返回降级值（-1 / null / false），调用方回落到数据库查询，
 * 业务功能完全不受影响。</p>
 *
 * <p>本类承担三类职责：</p>
 * <ol>
 *   <li>活动浏览量的高并发累加（Redis Hash 计数，定时批量回写数据库）；</li>
 *   <li>低频变更数据的读缓存（活动/社团分类列表）；</li>
 *   <li>统计聚合结果的短 TTL 缓存（看板、趋势图，避免重复全表聚合）。</li>
 * </ol>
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

    // ==================== 可用性探测 ====================

    /**
     * 探测 Redis 可用性（应用启动完成后调用一次）
     */
    public boolean probe() {
        try {
            String pong = redisTemplate.execute(
                    (org.springframework.data.redis.core.RedisCallback<String>) conn -> {
                        conn.ping();
                        return "PONG";
                    });
            available = true;
            warned = false;
            log.info("Redis 连接正常，已启用缓存加速（PING => {}）", pong);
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

    // ==================== 浏览量累加（Hash 计数） ====================

    /**
     * 浏览量 +1，写入 Redis Hash 的对应字段（activityId => 增量）
     *
     * @return 当前累计增量；Redis 不可用时返回 -1，调用方应直接落库
     */
    public long incrViewCount(Long activityId) {
        if (!available || activityId == null) {
            return -1;
        }
        try {
            Long value = redisTemplate.opsForHash()
                    .increment(CacheKeys.ACTIVITY_VIEW, String.valueOf(activityId), 1L);
            ensureViewKeyExpire();
            return value == null ? -1 : value;
        } catch (Exception e) {
            degrade(e);
            return -1;
        }
    }

    /**
     * 读取某活动尚未回写数据库的浏览量增量
     *
     * @return 增量；无记录或 Redis 不可用返回 0
     */
    public long getViewDelta(Long activityId) {
        if (!available || activityId == null) {
            return 0;
        }
        try {
            Object value = redisTemplate.opsForHash()
                    .get(CacheKeys.ACTIVITY_VIEW, String.valueOf(activityId));
            return value == null ? 0 : Long.parseLong(String.valueOf(value));
        } catch (Exception e) {
            degrade(e);
            return 0;
        }
    }

    /**
     * 取出全部待回写的浏览量增量（activityId => 增量），供定时任务批量刷库
     */
    public Map<Long, Long> drainViewDeltas() {
        if (!available) {
            return Collections.emptyMap();
        }
        try {
            Map<Object, Object> raw = redisTemplate.opsForHash().entries(CacheKeys.ACTIVITY_VIEW);
            if (raw == null || raw.isEmpty()) {
                return Collections.emptyMap();
            }
            Map<Long, Long> result = new HashMap<>(raw.size());
            for (Map.Entry<Object, Object> entry : raw.entrySet()) {
                try {
                    long delta = Long.parseLong(String.valueOf(entry.getValue()));
                    if (delta > 0) {
                        result.put(Long.parseLong(String.valueOf(entry.getKey())), delta);
                    }
                } catch (NumberFormatException ignore) {
                    // 脏字段直接跳过
                }
            }
            return result;
        } catch (Exception e) {
            degrade(e);
            return Collections.emptyMap();
        }
    }

    /**
     * 批量读取多个活动尚未回写的浏览量增量（列表页用一次 multiGet，避免逐条往返）
     *
     * @return activityId => 增量（只含有增量的活动）
     */
    public Map<Long, Long> getViewDeltas(java.util.Collection<Long> activityIds) {
        if (!available || activityIds == null || activityIds.isEmpty()) {
            return Collections.emptyMap();
        }
        try {
            java.util.List<String> fields = activityIds.stream()
                    .filter(java.util.Objects::nonNull)
                    .map(String::valueOf)
                    .collect(java.util.stream.Collectors.toList());
            if (fields.isEmpty()) {
                return Collections.emptyMap();
            }
            java.util.List<String> values = redisTemplate.<String, String>opsForHash()
                    .multiGet(CacheKeys.ACTIVITY_VIEW, fields);
            Map<Long, Long> result = new HashMap<>(values.size());
            for (int i = 0; i < values.size(); i++) {
                String value = values.get(i);
                if (value == null) {
                    continue;
                }
                try {
                    long delta = Long.parseLong(String.valueOf(value));
                    if (delta > 0) {
                        result.put(Long.parseLong(fields.get(i)), delta);
                    }
                } catch (NumberFormatException ignore) {
                    // 脏字段跳过
                }
            }
            return result;
        } catch (Exception e) {
            degrade(e);
            return Collections.emptyMap();
        }
    }

    /**
     * 扣减已回写的增量
     * <p>用「减去 delta」而不是「删除字段」，可以避免回写期间新到的累加被误删。</p>
     */
    public void subtractViewDelta(Long activityId, long delta) {
        if (!available || activityId == null || delta <= 0) {
            return;
        }
        try {
            String field = String.valueOf(activityId);
            Long remain = redisTemplate.opsForHash()
                    .increment(CacheKeys.ACTIVITY_VIEW, field, -delta);
            if (remain != null && remain <= 0) {
                redisTemplate.opsForHash().delete(CacheKeys.ACTIVITY_VIEW, field);
            }
        } catch (Exception e) {
            degrade(e);
        }
    }

    private void ensureViewKeyExpire() {
        Long ttl = redisTemplate.getExpire(CacheKeys.ACTIVITY_VIEW);
        if (ttl == null || ttl < 0) {
            redisTemplate.expire(CacheKeys.ACTIVITY_VIEW, Duration.ofDays(2));
        }
    }

    // ==================== 通用 JSON 缓存 ====================

    /**
     * 读缓存（JSON 字符串）
     */
    public String getJson(String key) {
        if (!available || key == null) {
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
     * 写缓存（JSON 字符串 + 过期秒数）
     */
    public void setJson(String key, String json, long seconds) {
        if (!available || key == null || json == null || seconds <= 0) {
            return;
        }
        try {
            redisTemplate.opsForValue().set(key, json, Duration.ofSeconds(seconds));
        } catch (Exception e) {
            degrade(e);
        }
    }

    /**
     * 删除单个 key（数据变更后主动失效）
     */
    public void delete(String key) {
        if (!available || key == null) {
            return;
        }
        try {
            redisTemplate.delete(key);
        } catch (Exception e) {
            degrade(e);
        }
    }

    /**
     * 按前缀批量删除（统计缓存有大量按 days/limit 组合出的 key，无法逐个列举）
     * <p>用 SCAN 而非 KEYS，避免大 key 空间下阻塞 Redis 主线程。</p>
     *
     * @return 实际删除的 key 数量
     */
    public long deleteByPrefix(String prefix) {
        if (!available || prefix == null) {
            return 0;
        }
        try {
            java.util.Set<String> keys = new java.util.HashSet<>();
            org.springframework.data.redis.core.ScanOptions options = org.springframework.data.redis.core.ScanOptions
                    .scanOptions().match(prefix + "*").count(200).build();
            try (org.springframework.data.redis.core.Cursor<String> cursor = redisTemplate.scan(options)) {
                while (cursor.hasNext()) {
                    keys.add(cursor.next());
                }
            }
            if (keys.isEmpty()) {
                return 0;
            }
            Long removed = redisTemplate.delete(keys);
            return removed == null ? 0 : removed;
        } catch (Exception e) {
            degrade(e);
            return 0;
        }
    }

    // ==================== 业务缓存失效 ====================

    /**
     * 让统计类缓存整体失效
     * <p>活动/报名/签到/评价任何写操作都会影响统计口径，统一在写完成后调用本方法。
     * 用前缀扫描批量删除，避免遗漏某种 days/limit 组合的 key。</p>
     */
    public void evictStats() {
        delete(CacheKeys.STAT_DASHBOARD);
        deleteByPrefix(CacheKeys.STAT_OVERVIEW);
    }

    /**
     * 事务提交后再让统计缓存失效
     * <p>写方法多在 {@code @Transactional} 里，如果提交前就清缓存，另一个并发请求
     * 可能立刻用「未提交的旧数据」把缓存又填回去，造成脏读。这里用 Spring 的
     * 事务同步机制把失效动作推迟到 afterCommit；不在事务中时退化为立即执行。</p>
     */
    public void evictStatsAfterCommit() {
        if (org.springframework.transaction.support.TransactionSynchronizationManager.isSynchronizationActive()) {
            org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(
                    new org.springframework.transaction.support.TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            evictStats();
                        }
                    });
        } else {
            evictStats();
        }
    }

    // ==================== 降级 ====================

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
