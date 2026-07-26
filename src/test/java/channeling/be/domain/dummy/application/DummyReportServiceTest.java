package channeling.be.domain.dummy.application;

import channeling.be.domain.dummy.infrastructure.DummyReportCache;
import channeling.be.domain.dummy.infrastructure.DummyReportLlmClient;
import channeling.be.domain.dummy.presentation.dto.DummyReportResDTO;
import channeling.be.domain.recommend.domain.RecommendReport;
import channeling.be.domain.recommend.domain.RecommendReportStatus;
import channeling.be.domain.recommend.domain.repository.RecommendReportRepository;
import channeling.be.response.code.status.ErrorStatus;
import channeling.be.response.exception.GeneralException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;
import java.util.concurrent.ThreadPoolExecutor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.BDDMockito.willThrow;

@ExtendWith(MockitoExtension.class)
class DummyReportServiceTest {

    private static final String URL = "https://youtu.be/dQw4w9WgXcQ";
    private static final String VIDEO_ID = "dQw4w9WgXcQ";

    @Mock RecommendReportRepository recommendReportRepository;
    @Mock DummyReportCache dummyReportCache;
    @Mock DummyReportLlmClient llmClient;

    ThreadPoolTaskExecutor executor;
    DummyReportServiceImpl service;

    @BeforeEach
    void setUp() {
        executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(1);
        executor.setQueueCapacity(1);
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
        executor.initialize();

        service = new DummyReportServiceImpl(
                recommendReportRepository, dummyReportCache, llmClient, executor, new ObjectMapper());
        ReflectionTestUtils.setField(service, "readTimeoutSeconds", 5L);
        ReflectionTestUtils.setField(service, "timeoutMarginSeconds", 1L);
    }

    @AfterEach
    void tearDown() {
        executor.shutdown();
    }

    private RecommendReport completedReport() {
        RecommendReport report = RecommendReport.builder()
                .youtubeVideoId(VIDEO_ID)
                .status(RecommendReportStatus.PENDING)
                .build();
        report.complete("[{\"title\":\"A\"}]", "{\"total_comment_count\":10}", "{\"view\":5}",
                "{\"categoryList\":[]}", "{\"title\":\"요약\"}");
        return report;
    }

    private DummyReportResDTO.Result generated() {
        return new DummyReportResDTO.Result(
                VIDEO_ID, DummyReportResDTO.Source.GENERATED, null, null, null, null, null, null);
    }

    @Test
    void invalidUrl_throwsBadRequest_withoutTouchingCacheOrLlm() {
        assertThatThrownBy(() -> service.generate("https://vimeo.com/123"))
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode())
                .isEqualTo(ErrorStatus._DUMMY_REPORT_INVALID_URL);

        verify(dummyReportCache, never()).get(anyString());
        verify(llmClient, never()).generate(anyString());
    }

    @Test
    void completedRecommendReport_isReusedWithoutLlmCall() {
        given(recommendReportRepository.findWithVideoByYoutubeVideoId(VIDEO_ID))
                .willReturn(Optional.of(completedReport()));

        DummyReportResDTO.Result result = service.generate(URL);

        assertThat(result.source()).isEqualTo(DummyReportResDTO.Source.RECOMMEND);
        assertThat(result.metrics().get("view").asInt()).isEqualTo(5);
        verify(llmClient, never()).generate(anyString());
        // 추천 테이블은 읽기 전용 — 더미 결과를 캐시에 다시 쓰지도 않는다
        verify(dummyReportCache, never()).put(anyString(), any());
    }

    @Test
    void pendingRecommendReport_isNotReused_andFallsThroughToGeneration() {
        RecommendReport pending = RecommendReport.builder()
                .youtubeVideoId(VIDEO_ID)
                .status(RecommendReportStatus.PENDING)
                .build();
        given(recommendReportRepository.findWithVideoByYoutubeVideoId(VIDEO_ID)).willReturn(Optional.of(pending));
        given(dummyReportCache.get(VIDEO_ID)).willReturn(Optional.empty());
        given(llmClient.generate(VIDEO_ID)).willReturn(generated());

        DummyReportResDTO.Result result = service.generate(URL);

        assertThat(result.source()).isEqualTo(DummyReportResDTO.Source.GENERATED);
    }

    @Test
    void cacheHit_returnsCachedResultWithoutLlmCall() {
        given(recommendReportRepository.findWithVideoByYoutubeVideoId(VIDEO_ID)).willReturn(Optional.empty());
        given(dummyReportCache.get(VIDEO_ID)).willReturn(Optional.of(generated()));

        DummyReportResDTO.Result result = service.generate(URL);

        assertThat(result.source()).isEqualTo(DummyReportResDTO.Source.CACHE);
        verify(llmClient, never()).generate(anyString());
    }

    @Test
    void miss_generatesAndCachesResult() {
        given(recommendReportRepository.findWithVideoByYoutubeVideoId(VIDEO_ID)).willReturn(Optional.empty());
        given(dummyReportCache.get(VIDEO_ID)).willReturn(Optional.empty());
        given(llmClient.generate(VIDEO_ID)).willReturn(generated());

        DummyReportResDTO.Result result = service.generate(URL);

        assertThat(result.source()).isEqualTo(DummyReportResDTO.Source.GENERATED);
        verify(dummyReportCache).put(VIDEO_ID, result);
    }

    @Test
    void generationFailure_throwsBadGateway_andDoesNotCache() {
        given(recommendReportRepository.findWithVideoByYoutubeVideoId(VIDEO_ID)).willReturn(Optional.empty());
        given(dummyReportCache.get(VIDEO_ID)).willReturn(Optional.empty());
        willThrow(new DummyReportLlmClient.DummyReportGenerationException("boom"))
                .given(llmClient).generate(VIDEO_ID);

        assertThatThrownBy(() -> service.generate(URL))
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode())
                .isEqualTo(ErrorStatus._DUMMY_REPORT_GENERATION_FAILED);

        verify(dummyReportCache, never()).put(anyString(), any());
    }

    @Test
    void generationHang_timesOut_throwsBadGateway_andDoesNotCache() {
        ReflectionTestUtils.setField(service, "readTimeoutSeconds", 0L);
        ReflectionTestUtils.setField(service, "timeoutMarginSeconds", 1L);
        given(recommendReportRepository.findWithVideoByYoutubeVideoId(VIDEO_ID)).willReturn(Optional.empty());
        given(dummyReportCache.get(VIDEO_ID)).willReturn(Optional.empty());
        given(llmClient.generate(VIDEO_ID)).willAnswer(invocation -> {
            Thread.sleep(10_000); // HTTP 타임아웃 밖에서 멈춘 상황
            return generated();
        });

        assertThatThrownBy(() -> service.generate(URL))
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode())
                .isEqualTo(ErrorStatus._DUMMY_REPORT_GENERATION_FAILED);

        verify(dummyReportCache, never()).put(anyString(), any());
    }

    @Test
    void poolSaturated_throwsTooManyRequests() {
        executor.shutdown(); // 이후 submit은 즉시 거절 — 풀 포화와 동일한 경로
        given(recommendReportRepository.findWithVideoByYoutubeVideoId(VIDEO_ID)).willReturn(Optional.empty());
        given(dummyReportCache.get(VIDEO_ID)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.generate(URL))
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode())
                .isEqualTo(ErrorStatus._DUMMY_REPORT_BUSY);

        verify(llmClient, never()).generate(anyString());
    }
}
