package com.club.platform.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 社团加入申请实体
 * <p>不建唯一索引：允许被拒后重新申请，重新申请时复用同一行
 * （{@code status} 改回 0、清空审核信息、刷新 {@code create_time}）。</p>
 */
@Data
@TableName("club_apply")
public class ClubApply implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long clubId;

    private Long userId;

    /** 0待审核 1已通过 2已拒绝 */
    private Integer status;

    /** 申请理由 */
    private String applyRemark;

    private Long auditUserId;

    private LocalDateTime auditTime;

    /** 审核意见 / 拒绝原因 */
    private String auditRemark;

    @TableLogic
    @TableField(select = false)
    private Integer deleted;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
