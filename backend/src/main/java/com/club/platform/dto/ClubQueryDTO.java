package com.club.platform.dto;

import lombok.Data;

/**
 * 社团列表查询条件
 */
@Data
public class ClubQueryDTO {

    private Long categoryId;

    private Integer status;

    private String keyword;

    /**
     * 只看我负责的社团（负责人社团管理用）
     * <p>为 true 时按当前登录用户的 presidentId 做数据级过滤；
     * 管理员不受限制，仍可查看全部社团。</p>
     */
    private Boolean mine;

    private Long current = 1L;

    private Long size = 10L;
}
