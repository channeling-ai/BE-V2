package channeling.be.domain.dummyreport.presentation;

import channeling.be.domain.dummyreport.presentation.dto.DummyReportReqDTO;
import channeling.be.domain.dummyreport.presentation.dto.DummyReportResDTO;
import channeling.be.response.exception.handler.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "체험용 리포트 API", description = "로그인 없이 유튜브 URL만으로 리포트를 즉석 생성하는 체험용 API입니다.")
public interface DummyReportSwagger {

    @Operation(
            summary = "체험용 리포트 생성",
            description = """
                    유튜브 URL을 넣으면 해당 영상의 리포트를 동기(blocking)로 생성해 반환합니다. 인증이 필요 없습니다.
                    추천 리포트에 이미 결과가 있거나 캐시가 적중하면 즉시 반환하고, 그렇지 않으면 새로 생성합니다(수 분 소요 가능).
                    - 400: 유튜브 URL 파싱 실패
                    - 429: 동시 생성 요청 초과 (잠시 후 재시도)
                    - 502: 리포트 생성 실패 (결과를 캐시하지 않음)
                    """
    )
    ApiResponse<DummyReportResDTO.Result> generate(DummyReportReqDTO.Generate request);
}
