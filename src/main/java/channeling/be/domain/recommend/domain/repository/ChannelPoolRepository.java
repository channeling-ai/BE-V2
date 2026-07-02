package channeling.be.domain.recommend.domain.repository;

import channeling.be.domain.recommend.domain.ChannelPool;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ChannelPoolRepository extends JpaRepository<ChannelPool, Long> {
    Optional<ChannelPool> findByYoutubeChannelId(String youtubeChannelId);

    List<ChannelPool> findBySubscriberCountIsNull();

    List<ChannelPool> findByIsLeaderTrue();
}
