package com.club.platform.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

/**
 * 统计分析 Mapper（跨表聚合查询）
 */
@Mapper
public interface StatMapper {

    /**
     * 平台总览：用户数、社团数、活动数、报名数、签到数、评价数
     */
    @Select("""
            SELECT
              (SELECT COUNT(*) FROM sys_user WHERE deleted = 0 AND status = 1)              AS userCount,
              (SELECT COUNT(*) FROM club WHERE deleted = 0 AND status = 1)                   AS clubCount,
              (SELECT COUNT(*) FROM activity WHERE deleted = 0)                              AS activityCount,
              (SELECT COUNT(*) FROM activity WHERE deleted = 0 AND status IN (3,4))          AS ongoingActivityCount,
              (SELECT COUNT(*) FROM activity_signup WHERE deleted = 0 AND status = 1)        AS signupCount,
              (SELECT COUNT(*) FROM activity_checkin WHERE status = 1)                       AS checkinCount,
              (SELECT COUNT(*) FROM activity_comment WHERE deleted = 0 AND status = 1)       AS commentCount,
              (SELECT IFNULL(ROUND(AVG(score), 2), 0) FROM activity_comment
                 WHERE deleted = 0 AND status = 1)                                           AS avgScore
            """)
    Map<String, Object> overview();

    /**
     * 近 N 天活动创建趋势
     */
    @Select("""
            SELECT DATE_FORMAT(create_time, '%Y-%m-%d') AS date, COUNT(*) AS count
            FROM activity
            WHERE deleted = 0 AND create_time >= DATE_SUB(CURDATE(), INTERVAL #{days} DAY)
            GROUP BY DATE_FORMAT(create_time, '%Y-%m-%d')
            ORDER BY date
            """)
    List<Map<String, Object>> activityTrend(@Param("days") int days);

    /**
     * 近 N 天报名趋势
     */
    @Select("""
            SELECT DATE_FORMAT(signup_time, '%Y-%m-%d') AS date, COUNT(*) AS count
            FROM activity_signup
            WHERE deleted = 0 AND signup_time >= DATE_SUB(CURDATE(), INTERVAL #{days} DAY)
            GROUP BY DATE_FORMAT(signup_time, '%Y-%m-%d')
            ORDER BY date
            """)
    List<Map<String, Object>> signupTrend(@Param("days") int days);

    /**
     * 活动分类分布（按活动数量）
     */
    @Select("""
            SELECT c.name AS name, COUNT(a.id) AS value
            FROM activity_category c
            LEFT JOIN activity a ON a.category_id = c.id AND a.deleted = 0
            WHERE c.deleted = 0
            GROUP BY c.id, c.name
            ORDER BY value DESC
            """)
    List<Map<String, Object>> categoryDistribution();

    /**
     * 社团活跃度排行（按活动数）
     */
    @Select("""
            SELECT cl.name AS name, COUNT(a.id) AS activityCount,
                   IFNULL(SUM(a.enrolled_count), 0) AS signupCount
            FROM club cl
            LEFT JOIN activity a ON a.club_id = cl.id AND a.deleted = 0
            WHERE cl.deleted = 0 AND cl.status = 1
            GROUP BY cl.id, cl.name
            ORDER BY activityCount DESC, signupCount DESC
            LIMIT #{limit}
            """)
    List<Map<String, Object>> clubRanking(@Param("limit") int limit);

    /**
     * 热门活动 TopN（按报名人数）
     */
    @Select("""
            SELECT a.id AS id, a.title AS title, a.enrolled_count AS enrolledCount,
                   a.capacity AS capacity, a.score_avg AS scoreAvg
            FROM activity a
            WHERE a.deleted = 0 AND a.status IN (3,4,5)
            ORDER BY a.enrolled_count DESC
            LIMIT #{limit}
            """)
    List<Map<String, Object>> hotActivities(@Param("limit") int limit);

    /**
     * 活动状态分布
     */
    @Select("""
            SELECT status AS status, COUNT(*) AS count
            FROM activity WHERE deleted = 0
            GROUP BY status ORDER BY status
            """)
    List<Map<String, Object>> statusDistribution();

    /**
     * 签到率统计（已结束活动）
     */
    @Select("""
            SELECT a.title AS title,
                   a.enrolled_count AS enrolledCount,
                   (SELECT COUNT(*) FROM activity_signup s
                    WHERE s.activity_id = a.id AND s.status = 1 AND s.checkin_status = 1 AND s.deleted = 0) AS checkinCount
            FROM activity a
            WHERE a.deleted = 0 AND a.status = 5
            ORDER BY a.end_time DESC
            LIMIT #{limit}
            """)
    List<Map<String, Object>> checkinRate(@Param("limit") int limit);
}
