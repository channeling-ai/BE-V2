package channeling.be.domain.dummyreport.presentation.dto;

import jakarta.validation.constraints.NotBlank;

public class DummyReportReqDTO {

    public record Generate(
            @NotBlank(message = "유튜브 URL을 입력해주세요.")
            String url
    ) {
    }
}
