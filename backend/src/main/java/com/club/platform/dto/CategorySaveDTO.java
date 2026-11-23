package com.club.platform.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 分类新增/编辑请求（社团分类与活动分类共用）
 */
@Data
public class CategorySaveDTO {

    private Long id;

    @NotBlank(message = "分类名称不能为空")
    @Size(max = 64, message = "分类名称过长")
    private String name;

    private String icon;

    private Integer sort;

    private Integer status;
}
