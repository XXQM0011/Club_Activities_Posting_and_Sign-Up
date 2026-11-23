package com.club.platform.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 社团成员实体
 */
@Data
@TableName("club_member")
public class ClubMember implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long clubId;

    private Long userId;

    /** 社团内角色 1成员 2负责人 */
    private Integer role;

    /** 1在册 0退出 */
    private Integer status;

    private LocalDateTime joinTime;
}
