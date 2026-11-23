package com.club.platform.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 公告视图
 */
@Data
public class NoticeVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private String title;

    private String content;

    private Integer type;

    private String typeText;

    private Long clubId;

    private String clubName;

    private Long publisherId;

    private String publisherName;

    private Integer isTop;

    private Integer status;

    private Integer viewCount;

    private LocalDateTime publishTime;

    private LocalDateTime createTime;
}
