package com.club.platform.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 社团新增/编辑请求
 */
@Data
public class ClubSaveDTO {

    /** 编辑时携带 */
    private Long id;

    @NotBlank(message = "社团名称不能为空")
    @Size(max = 100, message = "社团名称过长")
    private String name;

    @NotNull(message = "请选择社团类型")
    private Long categoryId;

    private String logo;

    @Size(max = 2000, message = "社团简介过长")
    private String intro;

    /** 负责人用户ID */
    private Long presidentId;

    private Integer status;
}
