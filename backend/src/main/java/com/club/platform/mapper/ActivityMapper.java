package com.club.platform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.club.platform.entity.Activity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * 活动 Mapper
 * <p>名额安全依赖 {@link #tryEnroll} 的条件原子更新，禁止改成"先查后改"。</p>
 */
@Mapper
public interface ActivityMapper extends BaseMapper<Activity> {

    /**
     * 抢占一个名额：仅当已报名人数小于上限时才 +1。
     *
     * @return 影响行数，0 表示名额已满
     */
    @Update("""
            UPDATE activity
            SET enrolled_count = enrolled_count + 1
            WHERE id = #{activityId}
              AND enrolled_count < capacity
              AND deleted = 0
            """)
    int tryEnroll(@Param("activityId") Long activityId, @Param("capacity") Integer capacity);

    /**
     * 释放一个名额（报名取消时调用），不会减到负数
     */
    @Update("""
            UPDATE activity
            SET enrolled_count = enrolled_count - 1
            WHERE id = #{activityId} AND enrolled_count > 0 AND deleted = 0
            """)
    int releaseSlot(@Param("activityId") Long activityId);

    /**
     * 候补人数 +1
     */
    @Update("UPDATE activity SET waitlist_count = waitlist_count + 1 WHERE id = #{activityId} AND deleted = 0")
    int incrWaitlist(@Param("activityId") Long activityId);

    /**
     * 候补人数 -1
     */
    @Update("""
            UPDATE activity
            SET waitlist_count = waitlist_count - 1
            WHERE id = #{activityId} AND waitlist_count > 0 AND deleted = 0
            """)
    int decrWaitlist(@Param("activityId") Long activityId);

    /**
     * 浏览量 +1（Redis 不可用时的降级路径）
     */
    @Update("UPDATE activity SET view_count = view_count + 1 WHERE id = #{activityId} AND deleted = 0")
    int incrViewCount(@Param("activityId") Long activityId);

    /**
     * 浏览量批量增加指定数值（Redis 增量回写时使用，一次 UPDATE 加 delta）
     *
     * @return 影响行数，0 表示活动已不存在
     */
    @Update("UPDATE activity SET view_count = view_count + #{delta} WHERE id = #{activityId} AND deleted = 0")
    int addViewCount(@Param("activityId") Long activityId, @Param("delta") long delta);

    /**
     * 悲观锁读取活动行，用于取消报名后的候补转正，防止并发重复转正
     */
    @Select("SELECT * FROM activity WHERE id = #{id} AND deleted = 0 FOR UPDATE")
    Activity selectByIdForUpdate(@Param("id") Long id);

    /**
     * 按时间批量流转状态：报名中 → 进行中
     */
    @Update("""
            UPDATE activity SET status = 4, update_time = NOW()
            WHERE status = 3 AND start_time <= NOW() AND deleted = 0
            """)
    int startOngoingActivities();

    /**
     * 按时间批量流转状态：进行中 → 已结束
     */
    @Update("""
            UPDATE activity SET status = 5, update_time = NOW()
            WHERE status = 4 AND end_time <= NOW() AND deleted = 0
            """)
    int finishOngoingActivities();

    /**
     * 全部活动状态为"报名中"且已过报名截止时间但未到开始时间的，保持报名中（不处理），
     * 该 SQL 用于把"报名中"且已过开始时间的直接推进（容错定时任务延迟）
     */
    @Update("""
            UPDATE activity SET status = 4, update_time = NOW()
            WHERE status = 3 AND start_time <= NOW() AND end_time > NOW() AND deleted = 0
            """)
    int autoStart();

    /**
     * 校准报名计数（每日定时任务或手动修复使用）
     */
    @Update("""
            UPDATE activity a
            SET a.enrolled_count = (SELECT COUNT(*) FROM activity_signup s
                                    WHERE s.activity_id = a.id AND s.status = 1 AND s.deleted = 0),
                a.waitlist_count = (SELECT COUNT(*) FROM activity_signup s
                                    WHERE s.activity_id = a.id AND s.status = 3 AND s.deleted = 0)
            """)
    int recalcCounters();
}
