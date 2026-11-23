package com.club.platform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.club.platform.entity.SysOperationLog;
import org.apache.ibatis.annotations.Mapper;

/**
 * 操作日志 Mapper
 */
@Mapper
public interface SysOperationLogMapper extends BaseMapper<SysOperationLog> {
}
