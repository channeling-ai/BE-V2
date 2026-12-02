package channeling.be.domain.task.domain.repository;

import channeling.be.domain.task.domain.Task;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface TaskRepository extends JpaRepository<Task, Long> {
    @Query("""
    SELECT t
    FROM Task t
    JOIN FETCH t.report r
    JOIN FETCH r.video v
    JOIN FETCH v.channel c
    JOIN FETCH c.member m
    WHERE t.id = :taskId
""")
    Optional<Task> findByIdFetchWithReportAndMember(@Param("taskId") Long taskId);

    Optional<Task> findByReportId(Long reportId);

    // 오래 PENDING인 Task id — 리퍼가 시간 기반으로 종결할 대상 (오래된 순, pageable로 한 번에 처리할 상한을 건다)
    @Query("""
        SELECT t.id
        FROM Task t
        WHERE (t.overviewStatus = channeling.be.domain.task.domain.TaskStatus.PENDING
               OR t.analysisStatus = channeling.be.domain.task.domain.TaskStatus.PENDING)
          AND t.createdAt < :threshold
        ORDER BY t.createdAt
    """)
    List<Long> findStalePendingTaskIds(@Param("threshold") LocalDateTime threshold, Pageable pageable);

    // 가드 업데이트 — PENDING일 때만 FAILED로 바꾼다. 반환값(바뀐 행 수)으로 알림 여부를 판단해
    //  방금 COMPLETED된 스텝을 FAILED로 덮어쓰는 레이스를 막는다.
    @Modifying(clearAutomatically = true)
    @Query("UPDATE Task t SET t.overviewStatus = 'FAILED' WHERE t.id = :id AND t.overviewStatus = 'PENDING'")
    int failOverviewStatusIfPending(@Param("id") Long id);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE Task t SET t.analysisStatus = 'FAILED' WHERE t.id = :id AND t.analysisStatus = 'PENDING'")
    int failAnalysisStatusIfPending(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM Task t WHERE t.report.id = :reportId")
    Optional<Task> findByReportIdWithLock(@Param("reportId") Long reportId);

    void deleteTaskByReportId(Long id);

    @Modifying(clearAutomatically = true)
    @Query("DELETE FROM Task t WHERE t.report.id IN :reportIds")
    void deleteAllByReportIdIn(@Param("reportIds") List<Long> reportIds);

    @Transactional
    @Modifying
    @Query("UPDATE Task t SET t.overviewStatus = 'COMPLETED' WHERE t.id = :id")
    void completeOverviewStatus(@Param("id") Long id);

    @Transactional
    @Modifying
    @Query("UPDATE Task t SET t.analysisStatus = 'COMPLETED' WHERE t.id = :id")
    void completeAnalysisStatus(@Param("id") Long id);

    @Transactional
    @Modifying
    @Query("UPDATE Task t SET t.overviewStatus = 'FAILED' WHERE t.id = :id")
    void failOverviewStatus(@Param("id") Long id);

    @Transactional
    @Modifying
    @Query("UPDATE Task t SET t.analysisStatus = 'FAILED' WHERE t.id = :id")
    void failAnalysisStatus(@Param("id") Long id);
}
