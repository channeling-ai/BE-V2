package channeling.be.domain.recommend.domain.repository;

import channeling.be.domain.recommend.domain.RecommendReport;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface RecommendReportRepository extends JpaRepository<RecommendReport, Long> {
    Optional<RecommendReport> findByYoutubeVideoId(String youtubeVideoId);
}
