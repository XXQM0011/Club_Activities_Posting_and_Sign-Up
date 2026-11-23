package com.club.platform.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 发表评价请求
 */
@Data
public class CommentSaveDTO {

    @NotNull(message = "评分不能为空")
    @Min(value = 1, message = "评分最低 1 分")
    @Max(value = 5, message = "评分最高 5 分")
    private Integer score;

    @NotBlank(message = "评价内容不能为空")
    @Size(min = 5, max = 1000, message = "评价内容需在 5-1000 字之间")
    private String content;

    /** 1 匿名 */
    private Integer anonymous;
}
