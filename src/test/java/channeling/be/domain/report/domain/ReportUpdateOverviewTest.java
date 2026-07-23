package channeling.be.domain.report.domain;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ReportUpdateOverviewTest {

    private Report report;

    @BeforeEach
    void setUp() {
        report = Report.builder().build();
    }

    @Test
    @DisplayName("overview 데이터가 정상적으로 저장된다")
    void updateOverview_normalCase() {
        report.updateOverview(
                "[{\"time\":\"0:00\",\"title\":\"intro\",\"content\":\"시작\"}]",
                1000L, 800.0,
                50L, 40.0,
                30L, 25.0,
                80, 75, 60,
                200L,
                100L, 20L, 50L, 30L,
                50.0, 10.0, 25.0, 15.0,
                "[{\"category\":\"positive\",\"content\":\"좋아요\"}]",
                "{\"title\":\"개요\",\"content\":\"내용\",\"tag\":\"tag1\"}",
                "{\"title\":\"seo\",\"content\":\"seo내용\",\"tag\":\"seo\"}"
        );

        assertThat(report.getView()).isEqualTo(1000L);
        assertThat(report.getViewChannelAvg()).isEqualTo(800.0);
        assertThat(report.getLikeCount()).isEqualTo(50L);
        assertThat(report.getComment()).isEqualTo(30L);
        assertThat(report.getConcept()).isEqualTo(80);
        assertThat(report.getSeo()).isEqualTo(75);
        assertThat(report.getRevisit()).isEqualTo(60);
        assertThat(report.getTotalCommentCount()).isEqualTo(200L);
        assertThat(report.getPositiveComment()).isEqualTo(100L);
        assertThat(report.getNegativeComment()).isEqualTo(20L);
        assertThat(report.getNeutralComment()).isEqualTo(50L);
        assertThat(report.getAdviceComment()).isEqualTo(30L);
        assertThat(report.getPositiveCommentPercent()).isEqualTo(50.0);
        assertThat(report.getNegativeCommentPercent()).isEqualTo(10.0);
        assertThat(report.getNeutralCommentPercent()).isEqualTo(25.0);
        assertThat(report.getAdviceCommentPercent()).isEqualTo(15.0);
        assertThat(report.getCommentSummary()).contains("positive");
        assertThat(report.getOverviewSummary()).contains("개요");
        assertThat(report.getSeoSummary()).contains("seo");
    }

    @Test
    @DisplayName("seoSummary가 null이면 기존 값이 유지된다")
    void updateOverview_seoSummaryNull_keepExisting() {
        // 먼저 overview로 seoSummary를 저장
        report.updateOverview(
                null, null, null, null, null, null, null,
                null, null, null, null,
                null, null, null, null,
                null, null, null, null,
                null, null,
                "{\"title\":\"existing-seo\"}"
        );

        // 두 번째 호출에서 seoSummary = null → 기존 값 유지
        report.updateOverview(
                null, null, null, null, null, null, null,
                null, null, null, null,
                null, null, null, null,
                null, null, null, null,
                null, null,
                null
        );

        assertThat(report.getSeoSummary()).isEqualTo("{\"title\":\"existing-seo\"}");
    }

    @Test
    @DisplayName("seoSummary가 null이 아니면 덮어쓴다")
    void updateOverview_seoSummaryNotNull_overwrite() {
        report.updateOverview(
                null, null, null, null, null, null, null,
                null, null, null, null,
                null, null, null, null,
                null, null, null, null,
                null, null,
                "{\"title\":\"new-seo\"}"
        );

        assertThat(report.getSeoSummary()).isEqualTo("{\"title\":\"new-seo\"}");
    }

    @Test
    @DisplayName("updateAnalysis가 모든 분석 필드를 저장한다")
    void updateAnalysis_normalCase() {
        report.updateAnalysis("이탈분석내용", "최적화내용", "{\"retention\":true}", "{\"title\":\"이탈요약\"}");

        assertThat(report.getLeaveAnalyze()).isEqualTo("이탈분석내용");
        assertThat(report.getOptimization()).isEqualTo("최적화내용");
        assertThat(report.getRetentionGraph()).isEqualTo("{\"retention\":true}");
        assertThat(report.getAnalysisSummary()).isEqualTo("{\"title\":\"이탈요약\"}");
    }

    @Test
    @DisplayName("updateAnalysis는 seoSummary를 건드리지 않는다")
    void updateAnalysis_doesNotTouchSeoSummary() {
        report.updateOverview(
                null, null, null, null, null, null, null,
                null, null, null, null,
                null, null, null, null,
                null, null, null, null,
                null, null,
                "{\"title\":\"overview-seo\"}"
        );

        report.updateAnalysis(null, null, null, null);

        assertThat(report.getSeoSummary()).isEqualTo("{\"title\":\"overview-seo\"}");
    }
}
