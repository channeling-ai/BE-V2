package channeling.be.global.resolver;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

class ClientIpResolverTest {

    private MockHttpServletRequest request() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("10.42.0.1"); // cloudflared 파드 IP — 이대로 쓰면 모든 요청이 한 IP로 보인다
        return request;
    }

    @Test
    void prefersCloudflareHeader() {
        MockHttpServletRequest request = request();
        request.addHeader("CF-Connecting-IP", "203.0.113.7");
        request.addHeader("X-Forwarded-For", "1.2.3.4");

        // cloudflared가 재작성하는 값이라 위조되지 않는다
        assertThat(ClientIpResolver.resolve(request)).isEqualTo("203.0.113.7");
    }

    @Test
    void fallsBackToFirstForwardedForEntry() {
        MockHttpServletRequest request = request();
        request.addHeader("X-Forwarded-For", "203.0.113.7, 70.41.3.18, 150.172.238.178");

        assertThat(ClientIpResolver.resolve(request)).isEqualTo("203.0.113.7");
    }

    @Test
    void fallsBackToRemoteAddrWhenNoHeaders() {
        assertThat(ClientIpResolver.resolve(request())).isEqualTo("10.42.0.1");
    }

    @Test
    void blankHeadersAreIgnored() {
        MockHttpServletRequest request = request();
        request.addHeader("CF-Connecting-IP", "  ");
        request.addHeader("X-Forwarded-For", " , 1.2.3.4");

        assertThat(ClientIpResolver.resolve(request)).isEqualTo("10.42.0.1");
    }
}
