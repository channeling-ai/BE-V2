package channeling.be.response.exception.handler;

import channeling.be.response.code.BaseErrorCode;
import channeling.be.response.exception.GeneralException;

public class RecommendHandler extends GeneralException {
    public RecommendHandler(BaseErrorCode code) {
        super(code);
    }
}
