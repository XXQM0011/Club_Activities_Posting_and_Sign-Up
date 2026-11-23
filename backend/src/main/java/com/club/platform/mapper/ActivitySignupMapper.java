package com.club.platform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.club.platform.entity.ActivitySignup;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * 活动报名 Mapper
 */
@Mapper
public interface ActivitySignupMapper extends BaseMapper<ActivitySignup> {

    /**
     * 查询某活动候补队列的队首（waitlist_no 最小者）
     */
    @Select("""
            SELECT * FROM activity_signup
            WHERE activity_id = #{activityId} AND status = 3 AND deleted = 0
            ORDER BY waitlist_no ASC, signup_time ASC
            LIMIT 1
            """)
    ActivitySignup selectFirstWaitlist(@Param("activityId") Long activityId);

    /**
     * 取下一个候补序号
     */
    @Select("""
            SELECT IFNULL(MAX(waitlist_no), 0) + 1 FROM activity_signup
            WHERE activity_id = #{activityId} AND deleted = 0
            """)
    int nextWaitlistNo(@Param("activityId") Long activityId);

    /**
     * 查询某用户在某活动的有效报名（待审核/已通过/候补中）
     */
    @Select("""
            SELECT * FROM activity_signup
            WHERE activity_id = #{activityId} AND user_id = #{userId}
              AND status IN (0, 1, 3) AND deleted = 0
            LIMIT 1
            """)
    ActivitySignup selectActiveSignup(@Param("activityId") Long activityId, @Param("userId") Long userId);

    /**
     * 查询某用户在某活动的已通过报名
     */
    @Select("""
            SELECT * FROM activity_signup
            WHERE activity_id = #{activityId} AND user_id = #{userId}
              AND status = 1 AND deleted = 0
            LIMIT 1
            """)
    ActivitySignup selectApprovedSignup(@Param("activityId") Long activityId, @Param("userId") Long userId);

    /**
     * 标记签到
     */
    @Update("""
            UPDATE activity_signup SET checkin_status = 1
            WHERE id = #{signupId} AND deleted = 0
            """)
    int markCheckedIn(@Param("signupId") Long signupId);

    /**
     * 候补转正：把队首候补改为已通过（带状态条件，防止并发重复转正）
     */
    @Update("""
            UPDATE activity_signup
            SET status = 1, waitlist_no = 0, audit_time = NOW()
            WHERE id = #{signupId} AND status = 3 AND deleted = 0
            """)
    int promoteWaitlist(@Param("signupId") Long signupId);

    /**
     * 统计某活动的签到人数
     */
    @Select("""
            SELECT COUNT(*) FROM activity_signup
            WHERE activity_id = #{activityId} AND status = 1 AND checkin_status = 1 AND deleted = 0
            """)
    int countCheckedIn(@Param("activityId") Long activityId);
}
