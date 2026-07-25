package channeling.be.domain.dummyreport.presentation;

import channeling.be.domain.dummyreport.application.DummyReportService;
import channeling.be.domain.dummyreport.presentation.dto.DummyReportReqDTO;
import channeling.be.domain.dummyreport.presentation.dto.DummyReportResDTO;
import channeling.be.response.exception.handler.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/dummy-reports")
@RequiredArgsConstructor
public class DummyReportController implements DummyReportSwagger {

    private final DummyReportService dummyReportService;

    /** 인증 없이 호출된다 (SecurityConfig의 anyRequest().permitAll() 적용 대상). */
    @Override
    @PostMapping
    public ApiResponse<DummyReportResDTO.Result> generate(@Valid @RequestBody DummyReportReqDTO.Generate request) {
        return ApiResponse.onSuccess(dummyReportService.generate(request.url()));
    }
}
