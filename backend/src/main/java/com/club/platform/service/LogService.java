package com.club.platform.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.club.platform.common.PageResult;
import com.club.platform.entity.SysOperationLog;
import com.club.platform.mapper.SysOperationLogMapper;
import com.club.platform.vo.OperationLogVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 操作日志查询服务
 */
@Service
@RequiredArgsConstructor
public class LogService {

    private final SysOperationLogMapper logMapper;

    /**
     * 日志分页查询
     */
    public PageResult<OperationLogVO> page(String keyword, String module, Integer success,
                                           LocalDateTime start, LocalDateTime end,
                                           long current, long size) {
        LambdaQueryWrapper<SysOperationLog> wrapper = new LambdaQueryWrapper<SysOperationLog>()
                .eq(StringUtils.hasText(module), SysOperationLog::getModule, module)
                .eq(success != null, SysOperationLog::getSuccess, success)
                .ge(start != null, SysOperationLog::getCreateTime, start)
                .le(end != null, SysOperationLog::getCreateTime, end)
                .and(StringUtils.hasText(keyword),
                        w -> w.like(SysOperationLog::getUsername, keyword)
                                .or().like(SysOperationLog::getOperation, keyword)
                                .or().like(SysOperationLog::getRequestUri, keyword))
                .orderByDesc(SysOperationLog::getCreateTime);

        Page<SysOperationLog> page = new Page<>(current, size);
        Page<SysOperationLog> result = logMapper.selectPage(page, wrapper);

        List<OperationLogVO> vos = new ArrayList<>(result.getRecords().size());
        for (SysOperationLog e : result.getRecords()) {
            OperationLogVO vo = new OperationLogVO();
            vo.setId(e.getId());
            vo.setUserId(e.getUserId());
            vo.setUsername(e.getUsername());
            vo.setModule(e.getModule());
            vo.setOperation(e.getOperation());
            vo.setMethod(e.getMethod());
            vo.setRequestUri(e.getRequestUri());
            vo.setParams(e.getParams());
            vo.setIp(e.getIp());
            vo.setCostTime(e.getCostTime());
            vo.setSuccess(e.getSuccess());
            vo.setErrorMsg(e.getErrorMsg());
            vo.setCreateTime(e.getCreateTime());
            vos.add(vo);
        }
        return PageResult.of(vos, result.getTotal(), result.getCurrent(), result.getSize());
    }

    /**
     * 清理 N 天前的日志
     */
    public long clean(int days) {
        LocalDateTime before = LocalDateTime.now().minusDays(Math.max(days, 1));
        return logMapper.delete(new LambdaQueryWrapper<SysOperationLog>()
                .lt(SysOperationLog::getCreateTime, before));
    }
}
