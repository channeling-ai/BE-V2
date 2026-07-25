package channeling.be.domain.dummyreport.application;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 체험용 더미 리포트 입력 URL → youtubeVideoId 추출기.
 * 익명 사용자가 임의로 붙여넣는 URL이라 형식이 제각각이므로, 경로 형태별로 명시적으로 매칭한다.
 * (VideoServiceImpl의 느슨한 추출기와 달리 videoId 위치를 특정해 오탐을 막는다.)
 */
public final class YoutubeUrlParser {

    private static final String VIDEO_ID = "([A-Za-z0-9_-]{11})";
    private static final String HOST = "(?:https?://)?(?:(?:www|m|music)\\.)?";

    // youtube.com/watch?v=ID (v 파라미터는 쿼리 어디에 있어도 됨)
    private static final Pattern WATCH = Pattern.compile(
            HOST + "youtube\\.com/watch\\?(?:.*&)?v=" + VIDEO_ID + "(?:[^A-Za-z0-9_-]|$)");

    // youtube.com/shorts/ID, /embed/ID, /live/ID, /v/ID
    private static final Pattern PATH_STYLE = Pattern.compile(
            HOST + "youtube\\.com/(?:shorts|embed|live|v)/" + VIDEO_ID + "(?:[^A-Za-z0-9_-]|$)");

    // youtu.be/ID
    private static final Pattern SHORT_LINK = Pattern.compile(
            "(?:https?://)?(?:www\\.)?youtu\\.be/" + VIDEO_ID + "(?:[^A-Za-z0-9_-]|$)");

    private static final Pattern[] PATTERNS = {WATCH, PATH_STYLE, SHORT_LINK};

    private YoutubeUrlParser() {
    }

    /**
     * @return 추출된 videoId, 지원하지 않는 형식이면 null
     */
    public static String extractVideoId(String url) {
        if (url == null) return null;
        String trimmed = url.trim();
        if (trimmed.isEmpty()) return null;

        for (Pattern pattern : PATTERNS) {
            Matcher matcher = pattern.matcher(trimmed);
            if (matcher.find()) {
                return matcher.group(1);
            }
        }
        return null;
    }
}
