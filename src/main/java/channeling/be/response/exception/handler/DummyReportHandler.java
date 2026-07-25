package channeling.be.response.exception.handler;

import channeling.be.response.code.BaseErrorCode;
import channeling.be.response.exception.GeneralException;

public class DummyReportHandler extends GeneralException {
    public DummyReportHandler(BaseErrorCode code) {
        super(code);
    }
}
