package com.club.platform.dto;

import lombok.Data;

/**
 * 社团加入申请分页查询条件
 */
@Data
public class ClubApplyQueryDTO {

    /** 社团ID，空则查当前负责人负责的全部社团（管理员查全部） */
    private Long clubId;

    /** 0待审核 1已通过 2已拒绝，空为全部 */
    private Integer status;

    private Long current = 1L;

    private Long size = 10L;
}
