package channeling.be.global.infrastructure.kafka.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.ToString;

/**
 * LLM이 report-result 토픽으로 발행하는 분석 결과 페이로드.
 * FastAPI Message.result 필드에 담겨 오며, AnalysisResult.model_dump(by_alias=True)로 직렬화된 camelCase JSON과 매핑된다.
 */
@Getter
@NoArgsConstructor
@ToString
public class AnalysisResultPayload {

    private Long reportId;
    private ViewerRetentionAnalysisPayload viewerRetentionAnalysis;
    private AlgorithmOptimizationPayload algorithmOptimization;
}
