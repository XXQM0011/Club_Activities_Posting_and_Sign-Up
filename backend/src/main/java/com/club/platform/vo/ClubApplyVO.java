package com.club.platform.vo;

import com.club.platform.constant.ClubApplyStatus;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 社团加入申请视图（负责人审核列表用）
 */
@Data
public class ClubApplyVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long clubId;

    private String clubName;

    private Long userId;

    /** 申请人真实姓名 */
    private String realName;

    private String username;

    private String studentNo;

    private String college;

    /** 0待审核 1已通过 2已拒绝 */
    private Integer status;

    private String statusText;

    private String applyRemark;

    private LocalDateTime auditTime;

    private String auditRemark;

    private LocalDateTime createTime;

    public static String statusText(Integer status) {
        if (status == null) {
            return "未知";
        }
        return switch (status) {
            case ClubApplyStatus.PENDING -> "待审核";
            case ClubApplyStatus.APPROVED -> "已通过";
            case ClubApplyStatus.REJECTED -> "已拒绝";
            default -> "未知";
        };
    }
}
