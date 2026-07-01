package channeling.be.domain.report.domain.repository;

import channeling.be.domain.report.domain.Report;
import channeling.be.domain.video.domain.Video;
import channeling.be.domain.video.domain.VideoCategory;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface ReportRepository extends JpaRepository<Report, Long> {
    @Query("""
    SELECT r
    FROM Report r
    JOIN FETCH r.video v
    JOIN FETCH v.channel c
    JOIN c.member m
    WHERE m.id = :memberId AND r.id = :reportId
""")
    Optional<Report> findByReportAndMember(@Param("reportId") Long reportId, @Param("memberId") Long memberId);


    Page<Report> findByVideoChannelIdAndVideoVideoCategoryOrderByUpdatedAtDesc(
		Long channelId,
		VideoCategory category,
		Pageable pageable
	);

	Page<Report> findByVideoChannelIdAndVideoVideoCategoryNotOrderByUpdatedAtDesc(
		Long channelId,
		VideoCategory category,
		Pageable pageable
	);

	@Query("""
    SELECT r
    FROM Report r
    JOIN Task t ON t.report = r
    WHERE t.id = :taskId
""")
	Optional<Report> findByTaskId(@Param("taskId") Long taskId);

	@Query("""
	SELECT COUNT(r) 
	FROM Report r
	JOIN Video v   ON r.video.id = v.id
	JOIN Channel c ON v.channel.id = c.id
	WHERE c.member.id = :memberId
	  AND r.createdAt >= :start
	""")
	long countMonthlyReports(
			@Param("memberId") Long memberId,
			@Param("start") LocalDateTime start
	);

	@Query("SELECT r FROM Report r WHERE r.video.channel.id = :channelId")
	List<Report> findAllByChannelId(@Param("channelId") Long channelId);

	// 영상+멤버의 가장 최근(직전) 리포트 1건 — AI 비교분석(previousReportId)용
	Optional<Report> findFirstByVideo_IdAndVideo_Channel_Member_IdOrderByCreatedAtDesc(Long videoId, Long memberId);

	// 동일 (영상, 분석기간) 리포트 1건 — unique 제약상 최대 1건. 중복/재생성 처리용
	Optional<Report> findByVideo_IdAndStartDateAndEndDate(Long videoId, java.time.LocalDate startDate, java.time.LocalDate endDate);

	// 리포트 리스트 조회 — 필요한 컬럼만 프로젝션하여 페이징 조회
	@Query(value = """
    SELECT r.id AS reportId,
           r.createdAt AS createdAt,
           r.startDate AS startDate,
           r.endDate AS endDate
    FROM Report r
    JOIN r.video v
    JOIN v.channel c
    JOIN c.member m
    WHERE m.id = :memberId AND v.id = :videoId
    ORDER BY r.createdAt DESC
""",
		countQuery = """
    SELECT COUNT(r)
    FROM Report r
    JOIN r.video v
    JOIN v.channel c
    JOIN c.member m
    WHERE m.id = :memberId AND v.id = :videoId
""")
	Page<ReportListItem> findReportListByVideoAndMember(
		@Param("videoId") Long videoId,
		@Param("memberId") Long memberId,
		Pageable pageable
	);

	interface ReportListItem {
		Long getReportId();
		java.time.LocalDateTime getCreatedAt();
		java.time.LocalDate getStartDate();
		java.time.LocalDate getEndDate();
	}
}
