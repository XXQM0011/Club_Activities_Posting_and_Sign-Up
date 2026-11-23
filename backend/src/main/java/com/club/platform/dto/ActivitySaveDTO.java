package com.club.platform.dto;

import jakarta.validation.constraints.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 活动新增/编辑请求
 */
@Data
public class ActivitySaveDTO {

    private Long id;

    @NotBlank(message = "活动标题不能为空")
    @Size(max = 150, message = "活动标题过长")
    private String title;

    private String cover;

    @NotNull(message = "请选择活动分类")
    private Long categoryId;

    @NotNull(message = "请选择主办社团")
    private Long clubId;

    @Size(max = 255, message = "活动摘要过长")
    private String summary;

    private String content;

    @Size(max = 200, message = "活动地点过长")
    private String location;

    @NotNull(message = "请选择活动开始时间")
    private LocalDateTime startTime;

    @NotNull(message = "请选择活动结束时间")
    private LocalDateTime endTime;

    @NotNull(message = "请选择报名开始时间")
    private LocalDateTime signupStartTime;

    @NotNull(message = "请选择报名截止时间")
    private LocalDateTime signupEndTime;

    @NotNull(message = "请填写人数上限")
    @Min(value = 1, message = "人数上限至少为 1")
    @Max(value = 100000, message = "人数上限过大")
    private Integer capacity;

    /** 报名是否需要审核 1是 0否 */
    private Integer needAudit;

    /** 是否直接提交审核（true 则创建后进入待审核） */
    private Boolean submit;
}
