package com.club.platform.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 公告新增/编辑请求
 */
@Data
public class NoticeSaveDTO {

    private Long id;

    @NotBlank(message = "公告标题不能为空")
    @Size(max = 150, message = "公告标题过长")
    private String title;

    private String content;

    /** 1系统公告 2社团通知 */
    @Min(value = 1, message = "公告类型有误")
    @Max(value = 2, message = "公告类型有误")
    private Integer type;

    private Long clubId;

    private Integer isTop;

    /** 1发布 0草稿 */
    private Integer status;
}
