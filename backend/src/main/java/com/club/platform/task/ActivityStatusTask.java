package com.club.platform.task;

import com.club.platform.mapper.ActivityMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 活动状态自动流转定时任务
 * <p>每 5 分钟扫描一次：</p>
 * <ul>
 *   <li>报名中(3) 且开始时间已到 → 进行中(4)</li>
 *   <li>进行中(4) 且结束时间已到 → 已结束(5)</li>
 * </ul>
 * 每天凌晨校准一次冗余计数，修正极端情况下可能出现的不一致。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ActivityStatusTask {

    private final ActivityMapper activityMapper;

    /**
     * 每 5 分钟自动流转活动状态
     */
    @Scheduled(cron = "0 */5 * * * ?")
    public void autoUpdateStatus() {
        try {
            int started = activityMapper.startOngoingActivities();
            int finished = activityMapper.finishOngoingActivities();
            if (started > 0 || finished > 0) {
                log.info("活动状态自动流转：开始 {} 条，结束 {} 条", started, finished);
            }
        } catch (Exception e) {
            log.error("活动状态自动流转失败", e);
        }
    }

    /**
     * 每天 03:00 校准报名计数
     */
    @Scheduled(cron = "0 0 3 * * ?")
    public void recalcCounters() {
        try {
            int rows = activityMapper.recalcCounters();
            log.info("活动报名计数校准完成，影响 {} 行", rows);
        } catch (Exception e) {
            log.error("活动报名计数校准失败", e);
        }
    }
}
