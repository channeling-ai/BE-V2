package channeling.be.domain.feedback.domain;

import channeling.be.domain.common.BaseEntity;
import channeling.be.domain.member.domain.Member;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.List;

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

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private List<String> imageUrls; // 첨부 이미지 S3 URL 목록 (jsonb로 저장, Hibernate가 직렬화 담당)
}
