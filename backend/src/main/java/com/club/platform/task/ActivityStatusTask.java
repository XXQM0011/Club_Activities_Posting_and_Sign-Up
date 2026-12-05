package com.club.platform.task;

import com.club.platform.mapper.ActivityMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 活动状态自动流转定时任务
 * <p>每 10 秒扫描一次：</p>
 * <ul>
 *   <li>报名中(3) 且开始时间已到 → 进行中(4)</li>
 *   <li>进行中(4) 且结束时间已到 → 已结束(5)</li>
 * </ul>
 * <p><b>为什么是 10 秒而不是 5 分钟。</b>最初写的是「每 5 分钟整点跑一次」的 cron，整 5 分钟才跑一次，
 * 结果负责人把活动开始时间设成 13:50:14，而 13:50:00 那一轮扫描时还差 14 秒没到点，
 * 只能等 13:55:00 那一轮，于是活动开始后近 5 分钟仍显示「报名中」，
 * 学生签不了到、负责人也看不到「进行中」的签到管理。
 * 状态流转是到点就该生效的强语义，不该让人等一个扫描周期，
 * 所以改成 10 秒一轮 —— 表很小（几十行），两条按时间条件更新的 UPDATE 开销可以忽略，
 * 且两条 SQL 都带完整的时间条件，重复执行天然幂等，不会因为跑得频繁而出错。</p>
 * <p>两条 SQL 都是「按时间条件推进」，因此即使后端停过一段时间，
 * 重启后第一轮扫描会把所有该流转的活动一次性补齐，不需要额外补偿逻辑。</p>
 * 每天凌晨校准一次冗余计数，修正极端情况下可能出现的不一致。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ActivityStatusTask {

    private final ActivityMapper activityMapper;

    /**
     * 每 10 秒自动流转活动状态
     */
    @Scheduled(cron = "*/10 * * * * ?")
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
