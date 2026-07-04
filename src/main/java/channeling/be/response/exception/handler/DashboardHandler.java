package channeling.be.response.exception.handler;

import channeling.be.response.code.BaseErrorCode;
import channeling.be.response.exception.GeneralException;

public class DashboardHandler extends GeneralException {
    public DashboardHandler(BaseErrorCode errorCode) {
        super(errorCode);
    }
}
