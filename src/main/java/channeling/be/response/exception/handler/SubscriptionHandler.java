package channeling.be.response.exception.handler;

import channeling.be.response.code.BaseErrorCode;
import channeling.be.response.exception.GeneralException;

public class SubscriptionHandler extends GeneralException {
    public SubscriptionHandler(BaseErrorCode errorCode) {
        super(errorCode);
    }
}
