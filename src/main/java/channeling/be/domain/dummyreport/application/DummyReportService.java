package channeling.be.domain.dummyreport.application;

import channeling.be.domain.dummyreport.presentation.dto.DummyReportResDTO;

public interface DummyReportService {

    /**
     * 유튜브 URL 하나로 체험용 리포트를 즉시(동기) 생성/조회한다.
     */
    DummyReportResDTO.Result generate(String url);
}
