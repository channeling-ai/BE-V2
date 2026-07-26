package channeling.be.domain.dummy.application;

import channeling.be.domain.dummy.presentation.dto.DummyReportResDTO;

public interface DummyReportService {

    /**
     * 유튜브 URL 하나로 체험용 리포트를 즉시(동기) 생성/조회한다.
     *
     * @param clientIp IP 단위 요청 제한에 쓴다. 서비스는 서블릿을 모르므로 컨트롤러가 해석해 넘긴다.
     */
    DummyReportResDTO.Result generate(String url, String clientIp);
}
