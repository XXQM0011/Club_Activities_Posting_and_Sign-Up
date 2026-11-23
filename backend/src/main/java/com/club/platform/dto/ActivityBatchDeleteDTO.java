package com.club.platform.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 活动批量删除请求
 */
@Data
public class ActivityBatchDeleteDTO {

    /** 待删除的活动 ID 列表 */
    @NotEmpty(message = "请选择要删除的活动")
    @Size(max = 100, message = "单次最多删除 100 条活动")
    private List<Long> ids;
}
