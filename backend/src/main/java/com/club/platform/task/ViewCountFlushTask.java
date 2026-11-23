package com.club.platform.task;

import com.club.platform.mapper.ActivityMapper;
import com.club.platform.service.CacheService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * 浏览量批量回写任务
 * <p>浏览活动详情时只在 Redis Hash 里 +1，避免每次详情页都 UPDATE 一次 activity 行
 * （热点活动会因此产生大量行锁竞争）。本任务每 30 秒把累加的增量批量刷回数据库，
 * 然后从 Redis 扣减对应数值。</p>
 *
 * <p><b>为什么用「扣减」而不是「删除字段」：</b>回写期间可能又有新的浏览累加进来，
 * 直接删除会把这段时间的增量丢掉；扣减只会减掉已经落库的部分。</p>
 *
 * <p>Redis 不可用时本任务自动空跑，浏览量改由
 * {@code ActivityService#detail} 直接落库，功能不受影响。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ViewCountFlushTask {

    private final CacheService cacheService;
    private final ActivityMapper activityMapper;

    /**
     * 每 30 秒回写一次浏览量增量
     * <p>同时承担「Redis 恢复探测」的职责：一旦 Redis 掉线被降级，本任务每 30 秒会重试一次
     * PING，连上来自动切回缓存模式，不需要重启后端。</p>
     */
    @Scheduled(fixedDelay = 30_000L, initialDelay = 30_000L)
    public void flushViewCount() {
        if (!cacheService.isAvailable()) {
            // 降级期间顺带探活，Redis 恢复后自动重新启用缓存
            boolean recovered = cacheService.probe();
            if (recovered) {
                log.info("Redis 已恢复，缓存自动重新启用");
            }
            return;
        }        Map<Long, Long> deltas = cacheService.drainViewDeltas();
        if (deltas.isEmpty()) {
            return;
        }
        int flushed = 0;
        for (Map.Entry<Long, Long> entry : deltas.entrySet()) {
            Long activityId = entry.getKey();
            long delta = entry.getValue();
            try {
                // 按增量批量加（一次 UPDATE 加 delta，而不是循环加 1）
                int rows = activityMapper.addViewCount(activityId, delta);
                if (rows > 0) {
                    cacheService.subtractViewDelta(activityId, delta);
                    flushed++;
                } else {
                    // 活动已被删除：清掉这个字段，避免无限累积
                    cacheService.subtractViewDelta(activityId, delta);
                }
            } catch (Exception e) {
                log.warn("浏览量回写失败 activityId={} delta={}：{}", activityId, delta, e.getMessage());
            }
        }
        if (flushed > 0) {
            log.info("浏览量回写完成：{} 个活动，共 {} 次浏览", flushed, deltas.values().stream().mapToLong(Long::longValue).sum());
        }
    }
}
