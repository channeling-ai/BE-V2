package channeling.be.domain.task.domain.repository;

import channeling.be.domain.task.domain.Task;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import org.springframework.transaction.annotation.Transactional;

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

    @Query("""
    SELECT t
    FROM Task t
    JOIN t.report r
    JOIN r.video v
    JOIN v.channel c
    JOIN c.member m
    WHERE v.id = :videoId
      AND m.id = :memberId
      AND (t.overviewStatus = 'PENDING'
           OR t.analysisStatus = 'PENDING'
           OR t.ideaStatus = 'PENDING')
""")
    Optional<Task> findPendingByVideoAndMember(
        @Param("videoId") Long videoId,
        @Param("memberId") Long memberId
    );
}
