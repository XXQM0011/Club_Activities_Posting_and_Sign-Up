package com.club.platform.service;

import com.club.platform.constant.ActivityStatus;
import com.club.platform.mapper.StatMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.*;

/**
 * 统计分析服务
 * <p>为管理端首页与统计报表提供聚合数据，全部来自数据库实时查询，
 * 趋势类接口会把缺失的日期补零，保证前端折线图连续。</p>
 */
@Service
@RequiredArgsConstructor
public class StatService {

    private final StatMapper statMapper;

    /**
     * 平台总览指标
     */
    public Map<String, Object> overview() {
        Map<String, Object> data = statMapper.overview();
        return data == null ? new LinkedHashMap<>() : new LinkedHashMap<>(data);
    }

    /**
     * 近 N 天活动创建趋势（补零）
     */
    public List<Map<String, Object>> activityTrend(int days) {
        int d = normalizeDays(days);
        return fillDates(statMapper.activityTrend(d), d);
    }

    /**
     * 近 N 天报名趋势（补零）
     */
    public List<Map<String, Object>> signupTrend(int days) {
        int d = normalizeDays(days);
        return fillDates(statMapper.signupTrend(d), d);
    }

    /**
     * 活动分类分布
     */
    public List<Map<String, Object>> categoryDistribution() {
        return statMapper.categoryDistribution();
    }

    /**
     * 社团活跃度排行
     */
    public List<Map<String, Object>> clubRanking(int limit) {
        return statMapper.clubRanking(normalizeLimit(limit));
    }

    /**
     * 热门活动
     */
    public List<Map<String, Object>> hotActivities(int limit) {
        return statMapper.hotActivities(normalizeLimit(limit));
    }

    /**
     * 活动状态分布（带中文名称，补齐 0 值状态）
     */
    public List<Map<String, Object>> statusDistribution() {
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
                ActivityStatus.FINISHED, ActivityStatus.CANCELLED
        };
        for (int status : allStatus) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("status", status);
            item.put("name", ActivityStatus.text(status));
            item.put("value", counts.getOrDefault(status, 0L));
            list.add(item);
        }
        return list;
    }

    /**
     * 签到率统计
     */
    public List<Map<String, Object>> checkinRate(int limit) {
        return statMapper.checkinRate(normalizeLimit(limit));
    }

    /**
     * 管理端首页看板：一次性返回全部图表数据，减少请求次数
     */
    public Map<String, Object> dashboard() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("overview", overview());
        data.put("activityTrend", activityTrend(7));
        data.put("signupTrend", signupTrend(7));
        data.put("statusDistribution", statusDistribution());
        data.put("categoryDistribution", categoryDistribution());
        data.put("clubRanking", clubRanking(5));
        data.put("hotActivities", hotActivities(5));
        return data;
    }

    // ==================== 内部方法 ====================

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
