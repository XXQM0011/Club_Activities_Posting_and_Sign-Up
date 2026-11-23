package com.club.platform.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 公告实体
 */
@Data
@TableName("notice")
public class Notice implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private String title;

    private String content;

    /** 1系统公告 2社团通知 */
    private Integer type;

    private Long clubId;

    private Long publisherId;

    private Integer isTop;

    /** 1已发布 0草稿 2已下线 */
    private Integer status;

    private Integer viewCount;

    private LocalDateTime publishTime;

    @TableLogic
    @TableField(select = false)
    private Integer deleted;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
