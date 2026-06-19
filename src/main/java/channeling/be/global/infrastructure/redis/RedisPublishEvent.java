package channeling.be.global.infrastructure.redis;

public record RedisPublishEvent(
        Long userId,
        String step,
        boolean success,
        Long reportId
) {
}
