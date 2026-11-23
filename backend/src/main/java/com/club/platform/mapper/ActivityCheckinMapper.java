package com.club.platform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.club.platform.entity.ActivityCheckin;
import org.apache.ibatis.annotations.Mapper;

/**
 * 活动签到 Mapper
 */
@Mapper
public interface ActivityCheckinMapper extends BaseMapper<ActivityCheckin> {
}
