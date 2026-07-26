package channeling.be.domain.dummy.presentation;

import channeling.be.domain.comment.domain.CommentType;
import channeling.be.domain.dummy.presentation.dto.DummyReportReqDTO;
import channeling.be.domain.dummy.presentation.dto.DummyReportSection;
import channeling.be.response.exception.handler.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;

@Tag(name = "체험용 리포트 API", description = "로그인 없이 유튜브 URL만으로 리포트를 즉석 생성하는 체험용 API입니다.")
public interface DummyReportSwagger {

    @Operation(
            summary = "체험용 리포트 섹션 생성/조회",
            description = """
                    유튜브 URL을 넣으면 해당 영상의 리포트를 동기(blocking)로 생성해, 요청한 섹션만 반환합니다. 인증이 필요 없습니다.
                    추천 리포트에 이미 결과가 있거나 캐시가 적중하면 즉시 반환하고, 그렇지 않으면 새로 생성합니다(수 분 소요 가능).

                    응답 shape은 일반 리포트(/reports) 및 추천 리포트(/recommend-reports)의 같은 섹션과 동일합니다.
                    - VIDEO     → DummyReportResDTO.VideoInfo (필드명은 VideoResDTO.ReportVideoInfo와 동일)
                    - OVERVIEW  → ReportResDto.OverviewReport
                    - ANALYSIS  → ReportResDto.AnalysisReport
                    - COMMENTS  → ReportResDto.getCommentsByType (type 파라미터 필수)

                    체험용 리포트는 대응하는 PK가 없어 reportId, commentId는 null이며,
                    생성하지 않는 항목(retentionGraph, viewerRetentionAnalysis)도 null입니다.
                    개요 요약(overviewSummary)은 OVERVIEW 응답에 포합되어있습니다.

                    섹션과 type 값은 대문자로 전달해야 합니다 (예: /dummy-reports/OVERVIEW).
                    같은 영상은 한 번만 생성되도록 배타 락이 걸리므로, 첫 섹션 응답(=캐시 적재) 이후 나머지를 호출하세요.
                    남용을 막기 위해 IP 단위 요청 수 제한과 전체 일일 비용 상한이 걸려 있습니다.
                    
                    - 400: 유튜브 URL 파싱 실패 / COMMENTS 인데 type 누락
                    - 429 DUMMY_REPORT429: 동시 생성 요청 초과 (풀 포화) — 즉시 재시도 가능
                    - 429 DUMMY_REPORT430: 같은 영상이 이미 생성 중 — 생성 완료를 기다린 뒤 재시도
                    - 429 DUMMY_REPORT431: IP 요청 수 제한 초과 — 다음 시간대까지 재시도 불가
                    - 502: 리포트 생성 실패 (결과를 캐시하지 않음)
                    - 503 DUMMY_REPORT503: 오늘의 체험 생성 예산 소진 — 새 생성만 막히고 기존 리포트 조회는 가능
                    """
    )
    ApiResponse<?> generate(
            @Parameter(description = "조회할 섹션 (VIDEO, OVERVIEW, ANALYSIS, COMMENTS)") DummyReportSection section,
            @Parameter(description = "COMMENTS 섹션에서만 사용하는 댓글 타입") CommentType commentType,
            DummyReportReqDTO.Generate request,
            @Parameter(hidden = true) HttpServletRequest httpRequest
    );
}
