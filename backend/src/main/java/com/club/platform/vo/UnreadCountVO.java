package com.club.platform.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 站内通知未读数视图
 * <p>{@code total} 为四个分类之和，其余按分类拆分，供前端红点角标使用。</p>
 */
@Data
public class UnreadCountVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 未读总数 */
    private Long total = 0L;

    /** 校级通知未读数 */
    private Long school = 0L;

    /** 社团通知未读数 */
    private Long club = 0L;

    /** 活动通知未读数 */
    private Long activity = 0L;

    /** 管理通知未读数 */
    private Long manage = 0L;

    public static UnreadCountVO of(long total, long school, long club, long activity, long manage) {
        UnreadCountVO vo = new UnreadCountVO();
        vo.setTotal(total);
        vo.setSchool(school);
        vo.setClub(club);
        vo.setActivity(activity);
        vo.setManage(manage);
        return vo;
    }
}
