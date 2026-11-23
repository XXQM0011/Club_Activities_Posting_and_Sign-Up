package com.club.platform.constant;

/**
 * Redis 缓存 key 统一管理
 * <p>集中定义 key 与 TTL，避免散落在各服务里拼字符串导致漏删缓存。</p>
 */
public final class CacheKeys {

    private CacheKeys() {
    }

    /** 活动浏览量累加（hash 之外的独立 key，前缀用于扫描批量回写） */
    public static final String ACTIVITY_VIEW = "club:activity:view:";

    /** 活动分类列表（变更极少，可长缓存） */
    public static final String ACTIVITY_CATEGORY = "club:category:activity";

    /** 社团分类列表 */
    public static final String CLUB_CATEGORY = "club:category:club";

    /** 统计看板聚合结果 */
    public static final String STAT_DASHBOARD = "club:stat:dashboard";

    /** 统计总览指标 */
    public static final String STAT_OVERVIEW = "club:stat:overview";

    /** 统计类数据 TTL（秒）：允许最多 1 分钟延迟，换取聚合查询不打满数据库 */
    public static final long STAT_TTL_SECONDS = 60;

    /** 分类列表 TTL（秒）：分类几乎不变，10 分钟足够，写操作会主动清除 */
    public static final long CATEGORY_TTL_SECONDS = 600;

    public static String activityView(Long activityId) {
        return ACTIVITY_VIEW + activityId;
    }
}
