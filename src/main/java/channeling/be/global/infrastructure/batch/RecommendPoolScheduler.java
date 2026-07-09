package channeling.be.global.infrastructure.batch;

import channeling.be.domain.recommend.application.RecommendPoolSyncService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class RecommendPoolScheduler {

    private final RecommendPoolSyncService recommendPoolSyncService;

    // 매일 새벽 3시 30분: 발굴 후 체급분류
    @Scheduled(cron = "0 30 3 * * ?")
    public void collect() {
        try {
            log.info("[추천배치] 시작");
            recommendPoolSyncService.discover();
            recommendPoolSyncService.cleanupOrphans();
            recommendPoolSyncService.classify();
            log.info("[추천배치] 완료");
        } catch (Exception e) {
            log.error("[추천배치] 실패 - {}", e.getMessage(), e);
        }
    }

    // 매일 6시: 리더 채널 최신영상 수집 (체급분류 이후)
    @Scheduled(cron = "0 0 6 * * ?")
    public void collectLeaders() {
        try {
            log.info("[추천배치-리더] 시작");
            recommendPoolSyncService.collectLeaders();
            log.info("[추천배치-리더] 완료");
        } catch (Exception e) {
            log.error("[추천배치-리더] 실패 - {}", e.getMessage(), e);
        }
    }
}
