package channeling.be.domain.TrendKeyword.domain;


import channeling.be.domain.channel.domain.Channel;
import channeling.be.domain.common.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Getter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class TrendKeyword extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "channel_id")
    private Channel channel;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    TrendKeywordType keywordType;

    @Column(nullable = false, length = 255)
    String keyword;

    @Column(nullable = false)
    Integer score;

    @Column
    private LocalDateTime startedAt;

    @Column
    private Integer previousScore;
}
