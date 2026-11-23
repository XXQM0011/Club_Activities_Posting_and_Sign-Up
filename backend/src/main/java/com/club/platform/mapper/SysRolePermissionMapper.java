package com.club.platform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.club.platform.entity.SysRolePermission;
import org.apache.ibatis.annotations.Mapper;

/**
 * 角色权限关联 Mapper
 */
@Mapper
public interface SysRolePermissionMapper extends BaseMapper<SysRolePermission> {
}
