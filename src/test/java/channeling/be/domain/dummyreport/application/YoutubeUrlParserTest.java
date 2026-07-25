package channeling.be.domain.dummyreport.application;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class YoutubeUrlParserTest {

    @ParameterizedTest
    @ValueSource(strings = {
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            "https://youtube.com/watch?v=dQw4w9WgXcQ",
            "http://www.youtube.com/watch?v=dQw4w9WgXcQ",
            "www.youtube.com/watch?v=dQw4w9WgXcQ",
            "https://m.youtube.com/watch?v=dQw4w9WgXcQ",
            "https://music.youtube.com/watch?v=dQw4w9WgXcQ",
            // 부가 파라미터가 붙거나 v가 뒤에 오는 경우
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ&t=30s",
            "https://www.youtube.com/watch?app=desktop&v=dQw4w9WgXcQ",
            // 단축/경로형
            "https://youtu.be/dQw4w9WgXcQ",
            "https://youtu.be/dQw4w9WgXcQ?si=abcdef",
            "https://www.youtube.com/shorts/dQw4w9WgXcQ",
            "https://www.youtube.com/embed/dQw4w9WgXcQ",
            "https://www.youtube.com/live/dQw4w9WgXcQ",
            // 공백 섞인 붙여넣기
            "  https://youtu.be/dQw4w9WgXcQ  ",
    })
    void extractsVideoIdFromSupportedForms(String url) {
        assertThat(YoutubeUrlParser.extractVideoId(url)).isEqualTo("dQw4w9WgXcQ");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            "   ",
            "not a url",
            "https://vimeo.com/123456789",
            // videoId 자리에 11자가 아닌 값
            "https://www.youtube.com/watch?v=short",
            "https://youtu.be/short",
            // 채널/검색 등 영상이 아닌 경로
            "https://www.youtube.com/@somechannel",
            "https://www.youtube.com/results?search_query=dQw4w9WgXcQ",
    })
    void returnsNullForUnsupportedInput(String url) {
        assertThat(YoutubeUrlParser.extractVideoId(url)).isNull();
    }

    @Test
    void videoIdMayContainHyphenAndUnderscore() {
        assertThat(YoutubeUrlParser.extractVideoId("https://youtu.be/a_b-c_d-e_f"))
                .isEqualTo("a_b-c_d-e_f");
    }
}
