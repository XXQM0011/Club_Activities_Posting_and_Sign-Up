package com.club.platform.dto;

import lombok.Data;

/**
 * 提交入社申请请求（可选）
 * <p>契约里 {@code POST /api/club/{clubId}/join} 入参可选，申请理由可为空，
 * 因此本 DTO 的字段全部非必填。</p>
 */
@Data
public class ClubApplySaveDTO {

    /** 申请理由 */
    private String applyRemark;
}
