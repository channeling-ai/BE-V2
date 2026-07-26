package channeling.be.domain.dummy.presentation;

import channeling.be.domain.comment.domain.CommentType;
import channeling.be.domain.dummy.application.DummyReportService;
import channeling.be.domain.dummy.presentation.dto.DummyReportConverter;
import channeling.be.domain.dummy.presentation.dto.DummyReportReqDTO;
import channeling.be.domain.dummy.presentation.dto.DummyReportSection;
import channeling.be.global.resolver.ClientIpResolver;
import channeling.be.response.code.status.ErrorStatus;
import channeling.be.response.exception.handler.ApiResponse;
import channeling.be.response.exception.handler.DummyReportHandler;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/dummy-reports")
@RequiredArgsConstructor
public class DummyReportController implements DummyReportSwagger {

    private final DummyReportService dummyReportService;
    private final DummyReportConverter dummyReportConverter;

    /** 인증 없이 호출된다 (SecurityConfig의 anyRequest().permitAll() 적용 대상). */
    @Override
    @PostMapping("/{section}")
    public ApiResponse<?> generate(@PathVariable("section") DummyReportSection section,
                                   @RequestParam(value = "type", required = false) CommentType commentType,
                                   @Valid @RequestBody DummyReportReqDTO.Generate request,
                                   HttpServletRequest httpRequest) {
        if (section == DummyReportSection.COMMENTS && commentType == null) {
            throw new DummyReportHandler(ErrorStatus._DUMMY_REPORT_COMMENT_TYPE_REQUIRED);
        }
        String clientIp = ClientIpResolver.resolve(httpRequest);
        return ApiResponse.onSuccess(
                dummyReportConverter.toSection(
                        dummyReportService.generate(request.url(), clientIp), section, commentType));
    }
}
