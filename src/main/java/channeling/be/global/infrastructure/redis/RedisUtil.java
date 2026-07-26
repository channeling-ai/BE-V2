package channeling.be.global.infrastructure.redis;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * 🔹 Redis 편의 메서드를 모아 둔 유틸리티 클래스
 *    - 문자열(String) 타입 전용 StringRedisTemplate을 주입받아 사용
 *    - 기본 CRUD + 만료시간 설정 기능 제공
 */
@Slf4j
@RequiredArgsConstructor
@Component
public class RedisUtil {
    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper;

    /** redis에 저장하는 구글 엑세스의 지속 시간 **/
    @Value("${jwt.google.access.expiration}")
    private Long googleAccessExpiration;

    /** JWT 액세스 토큰 만료 시간 (초) */
    @Value("${jwt.access.expiration}")
    private Long accessExpiration;

    /** Redis에 저장할 구글 액세스 토큰 키 접두사 */
    private static final String GOOGLE_ACCESS_TOKEN_PREFIX = "GOOGLE_AT_";

    /** Redis에 저장할 블랙리스트 키 접두사 */
    public static final String BLACKLIST_TOKEN_PREFIX = "BL_";


    /**
     *  key로부터 value 조회
     *  @return 값이 없으면 null
     *  */
    public String getData(String key) {
        ValueOperations<String, String> valueOperations = stringRedisTemplate.opsForValue();
        return valueOperations.get(key);
    }

    /**
     *  해당 key 존재 여부 확인
     *  @return 존재하면 true, 없으면 false
     *  */
    public boolean existData(String key) {
        return Boolean.TRUE.equals(stringRedisTemplate.hasKey(key));
    }


    /**
     *  만료시간 없이 key‑value 저장
     *  */
    public void setData(String key, String value) {
        ValueOperations<String, String> valueOperations = stringRedisTemplate.opsForValue();
        valueOperations.set(key, value);
    }


    /**
     *  만료시간(duration 초)과 함께 key‑value 저장
     *  @param duration 초 단위 TTL(Time To Live)
     *  */
    public void setDataExpire(String key, String value, long duration) {
        ValueOperations<String, String> valueOperations = stringRedisTemplate.opsForValue();
        Duration expireDuration = Duration.ofSeconds(duration);
        valueOperations.set(key, value, expireDuration);
    }

    /**
     *  key 삭제
     *  */
    public void deleteData(String key) {
        stringRedisTemplate.delete(key);
    }


    /**
     * 멤버 ID를 키로 하여 구글 액세스 토큰을 Redis에 만료시간과 함께 저장합니다.
     *
     * @param memberId 멤버의 고유 ID
     * @param googleAccessToken 구글 액세스 토큰
     */
    public void saveGoogleAccessToken(Long memberId, String googleAccessToken) {
        String key = GOOGLE_ACCESS_TOKEN_PREFIX + memberId;
        stringRedisTemplate.opsForValue().set(key, googleAccessToken, Duration.ofSeconds(googleAccessExpiration)); // 덮어씌우기
    }

    /**
     * 멤버 ID로 저장된 구글 액세스 토큰을 조회합니다.
     *
     * @param memberId 멤버의 고유 ID
     * @return 저장된 구글 액세스 토큰 (없으면 null)
     */
    public String getGoogleAccessToken(Long memberId) {
        String key = GOOGLE_ACCESS_TOKEN_PREFIX + memberId;
        return stringRedisTemplate.opsForValue().get(key);
    }

    public Long getGoogleAccessTokenExpire(Long memberId) {
        String key = GOOGLE_ACCESS_TOKEN_PREFIX + memberId;
        // TTL (Time To Live)을 초 단위로 가져옴
        return stringRedisTemplate.getExpire(key, TimeUnit.SECONDS);
    }

    /**
     * 원자적으로 key가 없을 때만 value를 설정하고 만료 시간을 지정 (Redis의 SET NX EX 명령을 활용)
     *
     * @param key Redis 키
     * @param value 저장할 값
     * @param duration 만료 시간 (초)
     * @return 성공 시 true, 이미 존재하면 false
     */
    public Boolean setIfAbsent(String key, String value, Long duration) {
        return stringRedisTemplate.opsForValue()
                .setIfAbsent(key, value, Duration.ofSeconds(duration));
    }

    /**
     * 저장된 값이 기대값과 일치할 때만 key를 삭제 (Lua로 조회·삭제를 한 트랜잭션으로 묶음).
     * 분산 락 해제에 쓴다 — TTL 만료 후 다른 요청이 새로 잡은 락을 남이 지우는 것을 막는다.
     *
     * @return 삭제했으면 true, 값이 다르거나 key가 없으면 false
     */
    public boolean deleteIfValueMatches(String key, String expectedValue) {
        Long deleted = stringRedisTemplate.execute(
                DELETE_IF_VALUE_MATCHES, List.of(key), expectedValue);
        return Long.valueOf(1L).equals(deleted);
    }

    /**
     * key를 delta만큼 증가시키고, **이번에 처음 만들어졌을 때만** TTL을 건다 (Lua로 원자 실행).
     * INCRBY와 EXPIRE를 나눠 호출하면 그 사이에 죽었을 때 TTL 없는 카운터가 영구히 남는다.
     * 창(hour/day) 단위 rate limit·누적 카운터에 쓴다.
     *
     * @return 증가 후 값
     */
    public long incrementWithTtl(String key, long delta, long ttlSeconds) {
        Long value = stringRedisTemplate.execute(
                INCREMENT_WITH_TTL, List.of(key), String.valueOf(delta), String.valueOf(ttlSeconds));
        return value == null ? 0L : value;
    }

    private static final RedisScript<Long> INCREMENT_WITH_TTL = RedisScript.of(
            "local v = redis.call('incrby', KEYS[1], ARGV[1]) " +
                    "if redis.call('ttl', KEYS[1]) < 0 then redis.call('expire', KEYS[1], ARGV[2]) end " +
                    "return v",
            Long.class);

    private static final RedisScript<Long> DELETE_IF_VALUE_MATCHES = RedisScript.of(
            "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end",
            Long.class);

    /**
     * 멤버 ID로 저장된 구글 액세스 토큰을 삭제합니다.
     *
     * @param memberId 멤버의 고유 ID
     */
    public void deleteGoogleAccessToken(Long memberId) {
        String key = GOOGLE_ACCESS_TOKEN_PREFIX + memberId;
        stringRedisTemplate.delete(key);
    }

    /**
     * 입력받은 토큰을 블랙리스트에 넣습니다.
     *
     * @param token 블랙리스트에 넣을 토큰 값
     */
    public void addAccessTokenToBlackList(String token) {
        String key = BLACKLIST_TOKEN_PREFIX + token;
        stringRedisTemplate.opsForValue().set(
                key,
                String.valueOf(1),
                Duration.ofSeconds(accessExpiration)
        );
    }

    // ── Redis Pub/Sub ──────────────────────────────────

    private static final String COMPLETE_CHANNEL = "complete";

    public void publishSuccess(Long userId, String step, Long reportId) {
        try {
            Map<String, Object> innerMap = new java.util.LinkedHashMap<>();
            innerMap.put("status", "success");
            innerMap.put("step", step);
            if (reportId != null) innerMap.put("report", reportId);
            String innerMessage = objectMapper.writeValueAsString(innerMap);
            String payload = objectMapper.writeValueAsString(
                    Map.of("userId", String.valueOf(userId), "message", innerMessage)
            );
            stringRedisTemplate.convertAndSend(COMPLETE_CHANNEL, payload);
            log.info("Redis 성공 알림 발행 - userId: {}, step: {}, reportId: {}", userId, step, reportId);
        } catch (Exception e) {
            log.error("Redis Publish 실패 - userId: {}, step: {}", userId, step, e);
        }
    }

    public void publishFailure(Long userId, String step, Long reportId) {
        try {
            Map<String, Object> innerMap = new java.util.LinkedHashMap<>();
            innerMap.put("status", "fail");
            innerMap.put("step", step);
            if (reportId != null) innerMap.put("report", reportId);
            String innerMessage = objectMapper.writeValueAsString(innerMap);
            String payload = objectMapper.writeValueAsString(
                    Map.of("userId", String.valueOf(userId), "message", innerMessage)
            );
            stringRedisTemplate.convertAndSend(COMPLETE_CHANNEL, payload);
            log.info("Redis 실패 알림 발행 - userId: {}, step: {}, reportId: {}", userId, step, reportId);
        } catch (Exception e) {
            log.error("Redis Publish 실패 - userId: {}, step: {}", userId, step, e);
        }
    }
}
