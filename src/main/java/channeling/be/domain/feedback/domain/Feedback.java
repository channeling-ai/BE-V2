package channeling.be.domain.feedback.domain;

import channeling.be.domain.common.BaseEntity;
import channeling.be.domain.member.domain.Member;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Getter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class Feedback extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content; // 문의사항/제안사항/문제점 내용 (길이 제한은 요청 DTO의 @Size에서 검증)

    @Column(columnDefinition = "TEXT")
    private String contactInfo; // 연락처 정보 (카카오톡, 인스타그램, 이메일 등)

    @Column(columnDefinition = "jsonb")
    private String imageUrls; // 첨부 이미지 S3 URL의 JSON 배열 문자열
}
