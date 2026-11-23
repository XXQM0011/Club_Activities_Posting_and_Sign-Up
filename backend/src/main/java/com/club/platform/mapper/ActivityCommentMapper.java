package com.club.platform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.club.platform.entity.ActivityComment;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/**
 * 活动评价 Mapper
 */
@Mapper
public interface ActivityCommentMapper extends BaseMapper<ActivityComment> {

    /**
     * 重算活动的平均分与评价数
     */
    @Update("""
            UPDATE activity a
            SET a.score_avg = IFNULL((SELECT ROUND(AVG(c.score), 2) FROM activity_comment c
                                      WHERE c.activity_id = a.id AND c.status = 1 AND c.deleted = 0), 0),
                a.comment_count = (SELECT COUNT(*) FROM activity_comment c
                                   WHERE c.activity_id = a.id AND c.status = 1 AND c.deleted = 0)
            WHERE a.id = #{activityId} AND a.deleted = 0
            """)
    int recalcScore(@Param("activityId") Long activityId);
}
