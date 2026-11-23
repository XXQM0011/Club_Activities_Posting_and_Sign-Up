package com.club.platform.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 活动批量删除结果
 */
@Data
public class BatchDeleteResultVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 成功删除条数 */
    private Integer deletedCount = 0;

    /** 被跳过的活动及原因 */
    private List<Skipped> skipped = new ArrayList<>();

    @Data
    public static class Skipped implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        private Long id;

        private String title;

        private String reason;

        public Skipped(Long id, String title, String reason) {
            this.id = id;
            this.title = title;
            this.reason = reason;
        }
    }

    public void addSkipped(Long id, String title, String reason) {
        this.skipped.add(new Skipped(id, title, reason));
    }
}
