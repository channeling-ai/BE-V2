package channeling.be.response.exception;

import channeling.be.response.code.status.ErrorStatus;
import channeling.be.response.exception.handler.ApiResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

/**
 * multipart 업로드 용량 초과(MaxUploadSizeExceededException) 전용 예외 처리.
 *
 * {@link ExceptionAdvice}는 {@code ResponseEntityExceptionHandler}를 상속하는데,
 * 이 부모 클래스가 Spring 6.1+부터 MaxUploadSizeExceededException을 이미 처리한다.
 * 같은 클래스 안에 동일 예외 핸들러를 두면 "Ambiguous @ExceptionHandler" 충돌이 나므로,
 * 상속하지 않는 별도 advice로 분리하고 최우선 순위를 부여해
 * 우리 응답 포맷(400 + ApiResponse)으로 내려준다.
 */
@Slf4j
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice
public class MultipartExceptionAdvice {

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiResponse<Object>> handleMaxUploadSizeExceeded(MaxUploadSizeExceededException e) {
        log.warn("업로드 용량 초과: {}", e.getMessage());
        ErrorStatus status = ErrorStatus._FEEDBACK_IMAGE_SIZE_EXCEEDED;
        return ResponseEntity
                .status(status.getHttpStatus())
                .body(ApiResponse.onFailure(status.getCode(), status.getMessage(), null));
    }
}
