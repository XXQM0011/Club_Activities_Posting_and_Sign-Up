package com.club.platform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.club.platform.entity.ClubMember;
import org.apache.ibatis.annotations.Mapper;

/**
 * 社团成员 Mapper
 */
@Mapper
public interface ClubMemberMapper extends BaseMapper<ClubMember> {
}
