package channeling.be.response.code.status;

import channeling.be.response.code.BaseErrorCode;
import channeling.be.response.code.ErrorReasonDTO;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;


@Getter
@AllArgsConstructor
public enum ErrorStatus implements BaseErrorCode {

    //가장 일반적인 응답
    _INTERNAL_SERVER_ERROR(HttpStatus.INTERNAL_SERVER_ERROR,"COMMON500", "서버 에러, 관리자에게 문의 바랍니다."),
    _BAD_REQUEST(HttpStatus.BAD_REQUEST, "COMMON400", "잘못된 요청입니다."),
    _UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "COMMON401", "인증이 필요합니다."),
    _FORBIDDEN(HttpStatus.FORBIDDEN, "COMMON403","금지된 요청입니다."),

    //서버로직도중 토큰 유실
    _GOOGLE_ACCESS_TOKEN_NOT_FOUND(HttpStatus.INTERNAL_SERVER_ERROR, "COMMON501", "구글 액세스 토큰이 존재하지 않습니다."),

    //유튜브 관련 에러
    _YOUTUBE_PLAYLIST_PULLING_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "YOUTUBE500", "유튜브 플레이리스트를 가져오는 중 에러가 발생했습니다."),
    _YOUTUBE_CHANNEL_NOT_FOUND(HttpStatus.BAD_REQUEST, "YOUTUBE402", "연결된 유튜브 채널이 없습니다. 유튜브 채널을 먼저 생성해주세요."),
    _LINK_NOT_VALID(HttpStatus.BAD_REQUEST, "YOUTUBE400", "유효하지 않은 유튜브 URL 입니다"),

    //채널 관련 에러
    _CHANNEL_NOT_FOUND(HttpStatus.BAD_REQUEST, "CHANNEL400","존재하지 않는 체널입니다."),
    _CHANNEL_NOT_MEMBER(HttpStatus.FORBIDDEN, "CHANNEL403", "해당 채널을 소유한 멤버가 아닙니다."),

    // 회원동의
    _MEMBER_AGREE_NOT_FOUND(HttpStatus.BAD_REQUEST, "MEMBER_AGREE400", "존재하지 않는 회원 동의입니다."),

    //멤버 관련 에러
    _MEMBER_NOT_FOUND(HttpStatus.BAD_REQUEST, "MEMBER400", "존재하지 않는 멤버입니다."),
    _SNS_LINK_INVALID(HttpStatus.BAD_REQUEST, "MEMBER401", "SNS 링크가 유효하지 않습니다."),

    //S3 관련 에러
    _FILE_UPLOAD_FAILED(HttpStatus.BAD_REQUEST, "S3400", "파일 업로드에 실패했습니다."),
    _FILE_DELETE_FAILED(HttpStatus.BAD_REQUEST, "S3401", "파일 삭제에 실패했습니다."),
    _IDEA_LIMIT_EXCEEDED(HttpStatus.BAD_REQUEST, "S3402", "아이디어 생성 한도를 초과했습니다."),

    //아이디어 관련 에러
    _IDEA_NOT_FOUND(HttpStatus.BAD_REQUEST, "IDEA400", "존재하지 않는 아이디어입니다."),
    _IDEA_NOT_MEMBER(HttpStatus.BAD_REQUEST, "IDEA403", "해당 아이디어를 소유한 멤버가 아닙니다."),

    //태스크 관련 에러
    _TASK_NOT_FOUND(HttpStatus.BAD_REQUEST, "TASK400", "존재하지 않는 태스크입니다."),
    _TASK_NOT_REPORT(HttpStatus.BAD_REQUEST, "TASK400", "해당 태스크와 연관된 리포트가 없습니다."),

    //리포트 관련 에러
    _REPORT_NOT_MEMBER(HttpStatus.BAD_REQUEST, "REPO403", "해당 리포트를 소유한 멤버가 아닙니다."),
    _REPORT_NOT_FOUND(HttpStatus.BAD_REQUEST, "REPO400", "존재하지 않는 리포트입니다."),
    _REPORT_NOT_TASK(HttpStatus.BAD_REQUEST, "REPO400", "해당 리포트와 연관된 태스크가 없습니다."),
    _REPORT_NOT_ANALYTICS(HttpStatus.BAD_REQUEST, "REPO400", "해당 리포트는 분석이 완료되지 않았습니다."),
    _REPORT_NOT_OVERVIEW(HttpStatus.BAD_REQUEST, "REPO400", "해당 리포트는 개요 생성이 완료되지 않았습니다."),
    _REPORT_NOT_IDEA(HttpStatus.BAD_REQUEST, "REPO400", "해당 리포트는 아이디어 생성이 완료되지 않았습니다."),
    _REPORT_NOT_CREATE(HttpStatus.INTERNAL_SERVER_ERROR, "REPORT500", "리포트 생성 중 오류가 발생하였습니다."),
    _REPORT_NOT_ALLOWED_DUMMY(HttpStatus.BAD_REQUEST, "REPO407", "더미데이터는 1 혹은 2로만 호출해주세요."),
    _REPORT_LIMIT_EXCEEDED(HttpStatus.FORBIDDEN, "REPO403", "리포트 생성 한도를 초과했습니다."),
    _REPORT_ALREADY_GENERATING(HttpStatus.CONFLICT, "REPO409", "해당 영상의 리포트가 이미 생성 중입니다. 잠시 후 완료되면 다시 시도해주세요."),

    //영상 관련 에러
    _VIDEO_NOT_FOUND(HttpStatus.BAD_REQUEST, "VIDEO400", "존재하지 않는 영상입니다."),
    _VIDEO_NOT_MEMBER(HttpStatus.BAD_REQUEST, "VIDEO403", "해당 영상을 소유한 멤버가 아닙니다."),

    //토큰 관련 에러
    _TOKEN_EXPIRED(HttpStatus.BAD_REQUEST, "TOKEN400", "토큰이 만료되었습니다. 재로그인 해주세요."),

    //추천 리포트 관련 에러
    _POOL_VIDEO_NOT_FOUND(HttpStatus.BAD_REQUEST, "RECOMMEND400", "존재하지 않는 추천 영상입니다."),
    _RECOMMEND_REPORT_NOT_FOUND(HttpStatus.BAD_REQUEST, "RECOMMEND401", "존재하지 않는 추천 리포트입니다."),
    _RECOMMEND_REPORT_NOT_READY(HttpStatus.BAD_REQUEST, "RECOMMEND402", "추천 리포트 생성이 완료되지 않았습니다."),

    //더미 관련 에러
    _DUMMY_NOT_FOUND(HttpStatus.BAD_REQUEST, "DUMMY404", "더미데이터가 존재하지 않습니다."),

    //체험용 더미 리포트 관련 에러
    _DUMMY_REPORT_INVALID_URL(HttpStatus.BAD_REQUEST, "DUMMY_REPORT400", "유효하지 않은 유튜브 URL 입니다."),
    _DUMMY_REPORT_COMMENT_TYPE_REQUIRED(HttpStatus.BAD_REQUEST, "DUMMY_REPORT401", "댓글 섹션 조회에는 type 파라미터가 필요합니다."),
    _DUMMY_REPORT_BUSY(HttpStatus.TOO_MANY_REQUESTS, "DUMMY_REPORT429", "지금 리포트 생성 요청이 몰려 있습니다. 잠시 후 다시 시도해주세요."),
    _DUMMY_REPORT_ALREADY_GENERATING(HttpStatus.TOO_MANY_REQUESTS, "DUMMY_REPORT430", "해당 영상의 리포트를 생성하는 중입니다. 잠시 후 다시 시도해주세요."),
    _DUMMY_REPORT_RATE_LIMITED(HttpStatus.TOO_MANY_REQUESTS, "DUMMY_REPORT431", "체험 요청 횟수를 초과했습니다. 잠시 후 다시 시도해주세요."),
    _DUMMY_REPORT_GENERATION_FAILED(HttpStatus.BAD_GATEWAY, "DUMMY_REPORT502", "리포트 생성 서버에 일시적인 문제가 발생했습니다. 잠시 후 다시 시도해주세요."),
    _DUMMY_REPORT_BUDGET_EXHAUSTED(HttpStatus.SERVICE_UNAVAILABLE, "DUMMY_REPORT503", "오늘의 체험 리포트 생성이 마감되었습니다. 내일 다시 시도해주세요."),

    //대시보드 관련 에러
    _DASHBOARD_NOT_FOUND(HttpStatus.NOT_FOUND, "DASHBOARD404", "대시보드 데이터가 아직 없습니다."),
    _SUGGESTION_NOT_FOUND(HttpStatus.NOT_FOUND, "SUGGESTION404", "존재하지 않는 제안입니다."),
    _SUGGESTION_NOT_MEMBER(HttpStatus.FORBIDDEN, "SUGGESTION403", "해당 제안을 소유한 멤버가 아닙니다."),

    //피드백 관련 에러
    _FEEDBACK_IMAGE_TYPE_INVALID(HttpStatus.BAD_REQUEST, "FEEDBACK400", "이미지는 JPG, JPEG, PNG 형식만 허용됩니다."),
    _FEEDBACK_IMAGE_COUNT_EXCEEDED(HttpStatus.BAD_REQUEST, "FEEDBACK401", "이미지는 최대 5개까지 첨부할 수 있습니다."),
    _FEEDBACK_IMAGE_SIZE_EXCEEDED(HttpStatus.BAD_REQUEST, "FEEDBACK402", "이미지 총 용량이 초과되었습니다. (총 최대 50MB)"),

    //구독 관련 에러
    _SUBSCRIPTION_NOT_FOUND(HttpStatus.NOT_FOUND, "SUBSCRIPTION404", "활성 구독이 존재하지 않습니다.")
    ;


    private final HttpStatus httpStatus;
    private final String code;
    private final String message;

    //실패 응답 생성.
    public ErrorReasonDTO getReason() {
        return ErrorReasonDTO.builder()
                .message(message)
                .code(code)
                .isSuccess(true)
                .build();
    }

    //http상태를 담은 실패 응답 생성
    public ErrorReasonDTO getReasonHttpStatus() {
        return ErrorReasonDTO.builder()
                .message(message)
                .code(code)
                .isSuccess(true)
                .httpStatus(httpStatus)
                .build();
    }
}
