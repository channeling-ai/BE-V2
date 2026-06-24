package channeling.be.domain.report.presentation;

import channeling.be.domain.member.domain.Member;
import channeling.be.domain.report.application.ReportService;
import channeling.be.response.exception.ExceptionAdvice;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;

import java.time.LocalDate;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class ReportControllerTest {

    @InjectMocks
    private ReportController controller;

    @Mock
    private ReportService reportService;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;
    private Member member;

    @BeforeEach
    void setUp() {
        member = Member.builder().build();
        objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

        HandlerMethodArgumentResolver loginMemberResolver = new HandlerMethodArgumentResolver() {
            @Override
            public boolean supportsParameter(MethodParameter parameter) {
                return parameter.getParameterType().equals(Member.class);
            }

            @Override
            public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                                          NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
                return member;
            }
        };

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(loginMemberResolver)
                .setControllerAdvice(new ExceptionAdvice())
                .build();
    }

    @Test
    @DisplayName("정상 요청 시 201이 아닌 200과 reportId/videoId를 반환한다")
    void createReport_success() throws Exception {
        given(reportService.createReport(any(), eq(1L), eq(LocalDate.of(2026, 3, 1)), eq(LocalDate.of(2026, 4, 1))))
                .willReturn(new ReportResDto.createReport(10L, 1L));

        String body = objectMapper.writeValueAsString(Map.of(
                "videoId", 1,
                "startDate", "2026-03-01",
                "endDate", "2026-04-01"
        ));

        mockMvc.perform(post("/reports")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.reportId").value(10))
                .andExpect(jsonPath("$.result.videoId").value(1));
    }

    @Test
    @DisplayName("videoId가 없으면 400을 반환한다")
    void createReport_missingVideoId_returns400() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "startDate", "2026-03-01",
                "endDate", "2026-04-01"
        ));

        mockMvc.perform(post("/reports")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("startDate가 없으면 400을 반환한다")
    void createReport_missingStartDate_returns400() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "videoId", 1,
                "endDate", "2026-04-01"
        ));

        mockMvc.perform(post("/reports")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("endDate가 없으면 400을 반환한다")
    void createReport_missingEndDate_returns400() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "videoId", 1,
                "startDate", "2026-03-01"
        ));

        mockMvc.perform(post("/reports")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("서비스에 videoId, startDate, endDate가 올바르게 전달된다")
    void createReport_passesCorrectParamsToService() throws Exception {
        given(reportService.createReport(any(), eq(1L), eq(LocalDate.of(2026, 3, 1)), eq(LocalDate.of(2026, 4, 1))))
                .willReturn(new ReportResDto.createReport(10L, 1L));

        String body = objectMapper.writeValueAsString(Map.of(
                "videoId", 1,
                "startDate", "2026-03-01",
                "endDate", "2026-04-01"
        ));

        mockMvc.perform(post("/reports")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk());

        verify(reportService).createReport(eq(member), eq(1L), eq(LocalDate.of(2026, 3, 1)), eq(LocalDate.of(2026, 4, 1)));
    }

    @Test
    @DisplayName("startDate가 endDate보다 이후이면 400과 검증 오류 메시지를 반환한다")
    void createReport_startDateAfterEndDate_returns400WithMessage() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "videoId", 1,
                "startDate", "2026-04-01",
                "endDate", "2026-03-01"
        ));

        mockMvc.perform(post("/reports")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.result.dateRangeValid").value("startDate는 endDate보다 이후일 수 없습니다."));
    }
}
