package channeling.be.domain.video.presentation;

import channeling.be.domain.member.domain.Member;
import channeling.be.domain.report.application.ReportService;
import channeling.be.domain.report.presentation.ReportResDto;
import channeling.be.domain.video.presentaion.VideoController;
import channeling.be.domain.video.application.VideoService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class VideoControllerTest {

    @InjectMocks
    private VideoController controller;

    @Mock
    private VideoService videoService;

    @Mock
    private ReportService reportService;

    private MockMvc mockMvc;
    private Member member;

    @BeforeEach
    void setUp() {
        member = Member.builder().build();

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
                .build();
    }

    @Test
    @DisplayName("리포트 리스트 조회 시 totalReportCount와 reportList를 반환한다")
    void getReportList_success() throws Exception {
        ReportResDto.ReportListRes response = new ReportResDto.ReportListRes(
                2,
                1,
                8,
                false,
                List.of(
                        new ReportResDto.ReportItem(1L, LocalDateTime.of(2026, 4, 1, 15, 30), LocalDate.of(2026, 3, 1), LocalDate.of(2026, 4, 1)),
                        new ReportResDto.ReportItem(2L, LocalDateTime.of(2026, 3, 1, 10, 0), LocalDate.of(2026, 2, 1), LocalDate.of(2026, 3, 1))
                )
        );
        given(reportService.getReportListByVideo(any(), eq(1L), anyInt(), anyInt())).willReturn(response);

        mockMvc.perform(get("/videos/1/reports"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.totalReportCount").value(2))
                .andExpect(jsonPath("$.result.page").value(1))
                .andExpect(jsonPath("$.result.hasNext").value(false))
                .andExpect(jsonPath("$.result.reportList[0].reportId").value(1))
                .andExpect(jsonPath("$.result.reportList[0].startDate").value("2026-03-01"))
                .andExpect(jsonPath("$.result.reportList[1].reportId").value(2));
    }

    @Test
    @DisplayName("리포트가 없는 영상은 totalReportCount 0, 빈 리스트를 반환한다")
    void getReportList_empty() throws Exception {
        given(reportService.getReportListByVideo(any(), eq(1L), anyInt(), anyInt()))
                .willReturn(new ReportResDto.ReportListRes(0, 1, 8, false, List.of()));

        mockMvc.perform(get("/videos/1/reports"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.totalReportCount").value(0))
                .andExpect(jsonPath("$.result.reportList").isEmpty());
    }
}
