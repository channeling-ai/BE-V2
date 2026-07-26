package channeling.be.global.infrastructure.nicepay;

import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * NicePay 신버전(V2 REST) HTTP 호출 담당.
 * 빌키발급 / 빌키승인(결제) / 거래조회.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NicepayClient {

    private final RestTemplate restTemplate;
    private final ObjectMapper om;

    @Value("${NICEPAY_CLIENT_KEY:}")
    private String clientKey;

    @Value("${NICEPAY_SECRET_KEY:}")
    private String secretKey;

    @Value("${NICEPAY_BASE_URL:https://sandbox-api.nicepay.co.kr}")
    private String baseUrl;

    /** 빌키발급(key-in). 성공 시 BID 반환, 실패 시 예외. */
    public String issueBillkey(String orderId, CardInfo card) {
        String encData = NicepayCryptoUtil.encData(
                card.cardNo(), card.expYear(), card.expMonth(), card.idNo(), card.cardPw(), secretKey);

        JsonNode r = postJson("/v1/subscribe/regist",
                Map.of("encData", encData, "orderId", orderId, "encMode", "A2"));

        String bid = r.path("bid").asText("");
        if (!"0000".equals(r.path("resultCode").asText()) || bid.isBlank()) {
            String msg = r.path("resultMsg").asText();
            log.warn("[NICEPAY] 빌키 발급 거절 (orderId={}, resultCode={}, 사유={})",
                    orderId, r.path("resultCode").asText(), msg);
            throw new IllegalStateException("빌키 발급 실패: " + msg);
        }
        log.info("[NICEPAY] 빌키 발급 성공 (orderId={})", orderId);
        return bid;
    }

    /** BID 로 결제(승인). resultCode 0000 이면 성공. 승인 성공/거절 여부만 PaymentResult 로 반환한다. */
    public PaymentResult charge(String bid, String orderId, int amount) {
        JsonNode r = postJson("/v1/subscribe/" + bid + "/payments",
                Map.of("orderId", orderId, "amount", amount, "goodsName", "채널링 구독",
                        "cardQuota", 0, "useShopInterest", false));
        String resultCode = r.path("resultCode").asText();
        String resultMsg = r.path("resultMsg").asText();
        boolean paid = "0000".equals(resultCode);
        if (paid) {
            log.info("[NICEPAY] 결제 승인 성공 (orderId={}, amount={}원)", orderId, amount);
        } else {
            // 카드 거절/한도초과 등 — 시스템 오류가 아니라 결제 실패이므로 WARN
            log.warn("[NICEPAY] 결제 승인 거절 (orderId={}, amount={}원, resultCode={}, 사유={})",
                    orderId, amount, resultCode, resultMsg);
        }
        return new PaymentResult(paid, r.path("tid").asText(""),
                r.path("receiptUrl").asText(""), resultMsg);
    }

    /** 빌키 삭제(구독 취소). 삭제 후엔 해당 BID 로 결제/복원 불가. 실패 시 예외. */
    public void deleteBillkey(String bid, String orderId) {
        JsonNode r = postJson("/v1/subscribe/" + bid + "/expire", Map.of("orderId", orderId));
        if (!"0000".equals(r.path("resultCode").asText())) {
            String msg = r.path("resultMsg").asText();
            log.warn("[NICEPAY] 빌키 삭제 거절 (orderId={}, resultCode={}, 사유={})",
                    orderId, r.path("resultCode").asText(), msg);
            throw new IllegalStateException("빌키 삭제 실패: " + msg);
        }
        log.info("[NICEPAY] 빌키 삭제 성공 (orderId={})", orderId);
    }

    // ── 내부 ─────────────────────────────────────────────
    private JsonNode postJson(String path, Map<String, Object> body) {
        try {
            HttpHeaders headers = headers();
            String resp = restTemplate.postForEntity(
                    baseUrl + path, new HttpEntity<>(om.writeValueAsString(body), headers), String.class).getBody();
            return om.readTree(resp);
        } catch (Exception e) {
            throw new IllegalStateException("NicePay 요청 실패: " + path, e);
        }
    }

    /** Basic 인증 + JSON 공통 헤더 */
    private HttpHeaders headers() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", "Basic " + NicepayCryptoUtil.basicAuth(clientKey, secretKey));
        return headers;
    }

    public record CardInfo(String cardNo, String expYear, String expMonth, String idNo, String cardPw) {
    }

    public record PaymentResult(boolean paid, String tid, String receiptUrl, String message) {
    }
}
