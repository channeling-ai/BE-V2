package channeling.be.response.exception.handler;

import channeling.be.response.code.BaseErrorCode;
import channeling.be.response.exception.GeneralException;

public class FeedbackHandler extends GeneralException {
    public FeedbackHandler(BaseErrorCode errorCode) {
        super(errorCode);
    }
}
