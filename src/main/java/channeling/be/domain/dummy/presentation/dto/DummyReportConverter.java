package channeling.be.domain.dummy.presentation.dto;

import channeling.be.domain.comment.domain.CommentType;
import channeling.be.domain.report.presentation.ReportBlobConverter;
import channeling.be.response.code.status.ErrorStatus;
import channeling.be.response.exception.handler.DummyReportHandler;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 체험용 리포트 생성 결과(4개 blob)를 섹션에 맞는 일반 리포트 응답 shape으로 변환한다.
 * 더미는 대응하는 PK가 없어 reportId는 null로 내려간다.
 */
@Component
@RequiredArgsConstructor
public class DummyReportConverter {

    private final ReportBlobConverter blobConverter;

    public Object toSection(DummyReportResDTO.Result result,
                            DummyReportSection section,
                            CommentType commentType) {
        return switch (section) {
            case VIDEO -> result.video();
            case OVERVIEW -> blobConverter.toOverview(
                    null,
                    text(result.summary()),
                    text(result.commentAnalysis()),
                    text(result.metrics()),
                    text(result.overviewSummary())
            );
            case ANALYSIS -> blobConverter.toAnalysis(null, text(result.algorithmOptimization()));
            case COMMENTS -> {
                if (commentType == null) {
                    throw new DummyReportHandler(ErrorStatus._DUMMY_REPORT_COMMENT_TYPE_REQUIRED);
                }
                yield blobConverter.toCommentsByType(text(result.commentAnalysis()), commentType);
            }
        };
    }

    private String text(JsonNode node) {
        return node == null || node.isNull() ? null : node.toString();
    }
}
