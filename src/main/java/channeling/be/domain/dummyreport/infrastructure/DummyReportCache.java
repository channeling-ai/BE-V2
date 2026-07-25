package channeling.be.domain.dummyreport.infrastructure;

import channeling.be.domain.dummyreport.presentation.dto.DummyReportResDTO;
import channeling.be.global.infrastructure.redis.RedisUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * 더미 리포트 결과 캐시 (Redis, TTL).
 * 추천 리포트 테이블을 오염시키지 않으려고 별도 저장소를 쓴다 — 체험 데이터는 버려도 되는 값이라 TTL이 적합.
 * 캐시 장애가 체험 요청을 실패시키지 않도록, 읽기/쓰기 예외는 삼키고 로그만 남긴다.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class DummyReportCache {

    private static final String KEY_PREFIX = "DUMMY_REPORT_";

    private final RedisUtil redisUtil;
    private final ObjectMapper objectMapper;

    @Value("${dummy-report.cache-ttl-seconds:86400}")
    private long ttlSeconds;

    public Optional<DummyReportResDTO.Result> get(String youtubeVideoId) {
        try {
            String cached = redisUtil.getData(key(youtubeVideoId));
            if (cached == null) return Optional.empty();
            return Optional.of(objectMapper.readValue(cached, DummyReportResDTO.Result.class));
        } catch (Exception e) {
            log.warn("더미 리포트 캐시 조회 실패 - videoId: {}", youtubeVideoId, e);
            return Optional.empty();
        }
    }

    public void put(String youtubeVideoId, DummyReportResDTO.Result result) {
        try {
            redisUtil.setDataExpire(key(youtubeVideoId), objectMapper.writeValueAsString(result), ttlSeconds);
        } catch (Exception e) {
            log.warn("더미 리포트 캐시 저장 실패 - videoId: {}", youtubeVideoId, e);
        }
    }

    private String key(String youtubeVideoId) {
        return KEY_PREFIX + youtubeVideoId;
    }
}
