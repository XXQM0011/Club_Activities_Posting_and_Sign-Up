package com.club.platform.service;

import com.club.platform.constant.ActivityStatus;
import com.club.platform.constant.CacheKeys;
import com.club.platform.mapper.StatMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.*;
import java.util.function.Supplier;

/**
 * 统计分析服务
 * <p>为管理端首页与统计报表提供聚合数据，趋势类接口会把缺失的日期补零，
 * 保证前端折线图连续。</p>
 *
 * <p><b>为什么要缓存：</b>看板一次要跑 7 条聚合 SQL（其中含全表 GROUP BY 与
 * 按日期分组），这些数据对「秒级实时」没有要求，但每次刷新首页都全量算一遍很浪费。
 * 这里统一走 {@link #cacheable}：先读 Redis（60 秒 TTL），未命中再查库并回填；
 * Redis 不可用时直接查库，功能与性能表现与未接缓存时完全一致。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StatService {

    private final StatMapper statMapper;
    private final CacheService cacheService;
    private final ObjectMapper objectMapper;

    /**
     * 平台总览指标
     */
    public Map<String, Object> overview() {
        return cacheable(CacheKeys.STAT_OVERVIEW + ":all", new TypeReference<Map<String, Object>>() {
        }, () -> {
            Map<String, Object> data = statMapper.overview();
            return data == null ? new LinkedHashMap<>() : new LinkedHashMap<>(data);
        });
    }

    /**
     * 近 N 天活动创建趋势（补零）
     */
    public List<Map<String, Object>> activityTrend(int days) {
        int d = normalizeDays(days);
        return cacheable(CacheKeys.STAT_OVERVIEW + ":activity-trend:" + d,
                new TypeReference<List<Map<String, Object>>>() {
                },
                () -> fillDates(statMapper.activityTrend(d), d));
    }

    /**
     * 近 N 天报名趋势（补零）
     */
    public List<Map<String, Object>> signupTrend(int days) {
        int d = normalizeDays(days);
        return cacheable(CacheKeys.STAT_OVERVIEW + ":signup-trend:" + d,
                new TypeReference<List<Map<String, Object>>>() {
                },
                () -> fillDates(statMapper.signupTrend(d), d));
    }

    /**
     * 活动分类分布
     */
    public List<Map<String, Object>> categoryDistribution() {
        return cacheable(CacheKeys.STAT_OVERVIEW + ":category",
                new TypeReference<List<Map<String, Object>>>() {
                },
                () -> statMapper.categoryDistribution());
    }

    /**
     * 社团活跃度排行
     */
    public List<Map<String, Object>> clubRanking(int limit) {
        int l = normalizeLimit(limit);
        return cacheable(CacheKeys.STAT_OVERVIEW + ":club-ranking:" + l,
                new TypeReference<List<Map<String, Object>>>() {
                },
                () -> statMapper.clubRanking(l));
    }

    /**
     * 热门活动
     */
    public List<Map<String, Object>> hotActivities(int limit) {
        int l = normalizeLimit(limit);
        return cacheable(CacheKeys.STAT_OVERVIEW + ":hot:" + l,
                new TypeReference<List<Map<String, Object>>>() {
                },
                () -> statMapper.hotActivities(l));
    }

    /**
     * 活动状态分布（带中文名称，补齐 0 值状态）
     */
    public List<Map<String, Object>> statusDistribution() {
        return cacheable(CacheKeys.STAT_OVERVIEW + ":status",
                new TypeReference<List<Map<String, Object>>>() {
                },
                () -> {
                    Map<Integer, Long> counts = new HashMap<>();
                    for (Map<String, Object> row : statMapper.statusDistribution()) {
                        Object statusObj = row.get("status");
                        Object countObj = row.get("count");
                        if (statusObj == null) {
                            continue;
                        }
                        int status = ((Number) statusObj).intValue();
                        long count = countObj == null ? 0L : ((Number) countObj).longValue();
                        counts.put(status, count);
                    }
                    List<Map<String, Object>> list = new ArrayList<>();
                    int[] allStatus = {
                            ActivityStatus.DRAFT, ActivityStatus.PENDING, ActivityStatus.REJECTED,
                            ActivityStatus.SIGNUP_OPEN, ActivityStatus.ONGOING,
                            ActivityStatus.FINISHED, ActivityStatus.CANCELLED,
                            ActivityStatus.DENIED
                    };
                    for (int status : allStatus) {
                        Map<String, Object> item = new LinkedHashMap<>();
                        item.put("status", status);
                        item.put("name", ActivityStatus.text(status));
                        item.put("value", counts.getOrDefault(status, 0L));
                        list.add(item);
                    }
                    return list;
                });
    }

    /**
     * 签到率统计
     */
    public List<Map<String, Object>> checkinRate(int limit) {
        int l = normalizeLimit(limit);
        return cacheable(CacheKeys.STAT_OVERVIEW + ":checkin-rate:" + l,
                new TypeReference<List<Map<String, Object>>>() {
                },
                () -> statMapper.checkinRate(l));
    }

    /**
     * 管理端首页看板：一次性返回全部图表数据，减少请求次数
     * <p>直接缓存拼装好的整体结果，避免首屏 7 次子查询各自读缓存。</p>
     */
    public Map<String, Object> dashboard() {
        return cacheable(CacheKeys.STAT_DASHBOARD, new TypeReference<Map<String, Object>>() {
        }, () -> {
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("overview", overview());
            data.put("activityTrend", activityTrend(7));
            data.put("signupTrend", signupTrend(7));
            data.put("statusDistribution", statusDistribution());
            data.put("categoryDistribution", categoryDistribution());
            data.put("clubRanking", clubRanking(5));
            data.put("hotActivities", hotActivities(5));
            return data;
        });
    }

    // ==================== 内部方法 ====================

    /**
     * 统一的「读缓存 → 回落查询 → 回填缓存」模板
     * <p>反序列化失败时按未命中处理（不抛异常），保证接口永不因缓存脏数据而失败。</p>
     */
    private <T> T cacheable(String key, TypeReference<T> type, Supplier<T> loader) {
        String cached = cacheService.getJson(key);
        if (cached != null) {
            try {
                return objectMapper.readValue(cached, type);
            } catch (Exception e) {
                log.debug("统计缓存反序列化失败 key={}：{}", key, e.getMessage());
                cacheService.delete(key);
            }
        }
        T value = loader.get();
        if (value != null) {
            try {
                cacheService.setJson(key, objectMapper.writeValueAsString(value),
                        CacheKeys.STAT_TTL_SECONDS);
            } catch (Exception e) {
                log.debug("统计缓存写入失败 key={}：{}", key, e.getMessage());
            }
        }
        return value;
    }

    private int normalizeDays(int days) {
        if (days <= 0) {
            return 7;
        }
        return Math.min(days, 90);
    }

    private int normalizeLimit(int limit) {
        if (limit <= 0) {
            return 10;
        }
        return Math.min(limit, 50);
    }

    /**
     * 把稀疏的按日期聚合结果补成连续日期序列
     */
    private List<Map<String, Object>> fillDates(List<Map<String, Object>> rows, int days) {
        Map<String, Long> counts = new HashMap<>();
        if (rows != null) {
            for (Map<String, Object> row : rows) {
                Object dateObj = row.get("date");
                Object countObj = row.get("count");
                if (dateObj == null) {
                    continue;
                }
                long count = countObj == null ? 0L : ((Number) countObj).longValue();
                counts.put(String.valueOf(dateObj), count);
            }
        }
        List<Map<String, Object>> list = new ArrayList<>(days);
        LocalDate today = LocalDate.now();
        for (int i = days - 1; i >= 0; i--) {
            String date = today.minusDays(i).toString();
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("date", date);
            item.put("count", counts.getOrDefault(date, 0L));
            list.add(item);
        }
        return list;
    }
}
