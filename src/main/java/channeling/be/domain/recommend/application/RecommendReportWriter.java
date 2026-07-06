package channeling.be.domain.recommend.application;

import channeling.be.domain.recommend.domain.RecommendReport;
import channeling.be.domain.recommend.domain.RecommendReportStatus;
import channeling.be.domain.recommend.domain.repository.PoolVideoRepository;
import channeling.be.domain.recommend.domain.repository.RecommendReportRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

// 리포트 최초 선점(insert)만 독립 트랜잭션으로 분리한다.
// unique(youtube_video_id) 충돌 시 이 내부 트랜잭션만 롤백되고, 호출측(generate) 트랜잭션은 정상 유지되어 재조회할 수 있다.
@Component
@RequiredArgsConstructor
public class RecommendReportWriter {

    private final RecommendReportRepository recommendReportRepository;
    private final PoolVideoRepository poolVideoRepository;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public RecommendReport insertPending(String youtubeVideoId, Long poolVideoId) {
        return recommendReportRepository.saveAndFlush(RecommendReport.builder()
                .youtubeVideoId(youtubeVideoId)
                .poolVideo(poolVideoRepository.getReferenceById(poolVideoId))
                .status(RecommendReportStatus.PENDING)
                .build());
    }
}
