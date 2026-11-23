package com.club.platform.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 操作日志视图
 */
@Data
public class OperationLogVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long userId;

    private String username;

    private String module;

    private String operation;

    private String method;

    private String requestUri;

    private String params;

    private String ip;

    private Long costTime;

    private Integer success;

    private String errorMsg;

    private LocalDateTime createTime;
}
