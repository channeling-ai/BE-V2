package channeling.be.global.resolver;

import jakarta.servlet.http.HttpServletRequest;

/**
 * 프록시 뒤에서 실제 클라이언트 IP를 뽑는다.
 * K3s는 traefik을 끄고 cloudflared가 ingress 역할을 하므로 getRemoteAddr()만 보면
 * 모든 요청이 터널 IP 하나로 보여 IP 단위 제한이 통째로 무력화된다.
 */
public final class ClientIpResolver {

    /** cloudflared가 직접 재작성하는 헤더라 클라이언트가 위조할 수 없다 — 1순위. */
    private static final String CF_CONNECTING_IP = "CF-Connecting-IP";
    private static final String X_FORWARDED_FOR = "X-Forwarded-For";

    private ClientIpResolver() {
    }

    public static String resolve(HttpServletRequest request) {
        String cloudflareIp = request.getHeader(CF_CONNECTING_IP);
        if (hasText(cloudflareIp)) {
            return cloudflareIp.trim();
        }

        // "client, proxy1, proxy2" — 맨 앞이 원 클라이언트
        String forwardedFor = request.getHeader(X_FORWARDED_FOR);
        if (hasText(forwardedFor)) {
            String first = forwardedFor.split(",")[0].trim();
            if (!first.isEmpty()) {
                return first;
            }
        }

        return request.getRemoteAddr();
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
