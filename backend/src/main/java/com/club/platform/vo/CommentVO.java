package com.club.platform.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 评价视图
 */
@Data
public class CommentVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long activityId;

    private String activityTitle;

    private Long userId;

    /** 匿名时脱敏为 "匿名用户" */
    private String userName;

    private String avatar;

    private Integer score;

    private String content;

    private Integer anonymous;

    private String replyContent;

    private LocalDateTime replyTime;

    private LocalDateTime createTime;

    /** 当前用户是否可回复（负责人/管理员） */
    private Boolean canReply;
}
