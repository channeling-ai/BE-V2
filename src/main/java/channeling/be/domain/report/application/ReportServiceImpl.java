package channeling.be.domain.report.application;

import channeling.be.domain.channel.domain.Channel;
import channeling.be.domain.channel.domain.repository.ChannelRepository;
import channeling.be.domain.comment.domain.CommentType;
import channeling.be.domain.comment.domain.repository.CommentRepository;
import channeling.be.domain.log.domain.DeleteType;
import channeling.be.domain.log.repository.ReportLogRepository;
import channeling.be.domain.member.domain.Member;
import channeling.be.domain.member.domain.SubscriptionPlan;
import channeling.be.domain.report.domain.PageType;
import channeling.be.domain.report.domain.Report;
import channeling.be.domain.report.domain.repository.ReportRepository;
import channeling.be.domain.report.presentation.ReportConverter;
import channeling.be.domain.report.presentation.ReportResDto;
import channeling.be.domain.report.presentation.dto.ReportResDTO;
import channeling.be.domain.task.domain.Task;
import channeling.be.domain.task.domain.TaskStatus;
import channeling.be.domain.task.domain.repository.TaskRepository;
import channeling.be.domain.video.domain.Video;
import channeling.be.domain.video.domain.VideoCategory;
import channeling.be.domain.video.domain.VideoType;
import channeling.be.domain.video.domain.repository.VideoRepository;
import channeling.be.global.infrastructure.kafka.KafkaMessageProducer;
import channeling.be.global.infrastructure.kafka.dto.producer.ReportPublishCommand;
import channeling.be.global.infrastructure.redis.RedisUtil;
import channeling.be.response.code.status.ErrorStatus;
import channeling.be.response.exception.handler.ChannelHandler;
import channeling.be.response.exception.handler.ReportHandler;
import channeling.be.response.exception.handler.TaskHandler;
import channeling.be.response.exception.handler.VideoHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Primary;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

@RequiredArgsConstructor
@Service
@Slf4j
@Primary
public class ReportServiceImpl implements ReportService {
    private final TaskRepository taskRepository;
    private final ReportRepository reportRepository;
    private final CommentRepository commentRepository;
    private final VideoRepository videoRepository;
    private final RedisUtil redisUtil;
    private final ReportDeleteService reportDeleteService;
    private final ChannelRepository channelRepository;
    private final ReportLogRepository reportLogRepository;
    private final KafkaMessageProducer kafkaMessageProducer;

    @Override
    @Transactional(readOnly = true)
    public ReportResDto.getReportAnalysisStatus getReportAnalysisStatus(Member member, Long reportId) {
        // 리포트 존재 확인
        if (!reportRepository.existsById(reportId)) {
            throw new ReportHandler(ErrorStatus._REPORT_NOT_FOUND);
        }

        //리포트 주인 확인
        Report report = reportRepository.findByReportAndMember(reportId, member.getId()).orElseThrow(() -> new ReportHandler(ErrorStatus._REPORT_NOT_MEMBER));

        //리포트로 연관된 task 조회 -> 없으면 애러 반환
        Task task =taskRepository.findByReportId(reportId)
                .orElseThrow(()-> new TaskHandler(ErrorStatus._TASK_NOT_FOUND));

        return ReportConverter.toReportAnalysisStatus(task,report);
    }

    @Override
    @Transactional(readOnly = true)
    public Report getReportByIdAndMember(Long reportId, Member member) {
        Report report = reportRepository.findById(reportId).orElseThrow(() -> new ReportHandler(ErrorStatus._REPORT_NOT_FOUND));
        return reportRepository.findByReportAndMember(report.getId(), member.getId()).orElseThrow(() -> new ReportHandler(ErrorStatus._REPORT_NOT_MEMBER));

    }

    @Override
    @Transactional(readOnly = true)
    public ReportResDto.getCommentsByType getCommentsByType(Report report, CommentType commentType) {
        return ReportConverter.toCommentsByType(commentType, commentRepository.findTop5ByReportAndCommentType(report, commentType));
    }

    @Override
    public Report checkReport(Long reportId, PageType type, Member member) {
        // TODO 태스크 삭제하지 않는다고 가정
        Task task = taskRepository.findByReportId(reportId)
                .orElseThrow(() -> new TaskHandler(ErrorStatus._REPORT_NOT_FOUND));

        switch (type) {
            case OVERVIEW:
                if (task.getOverviewStatus() != TaskStatus.COMPLETED)
                    throw new TaskHandler(ErrorStatus._REPORT_NOT_OVERVIEW);
                break;
            case ANALYSIS:
                if (task.getAnalysisStatus() != TaskStatus.COMPLETED)
                    throw new TaskHandler(ErrorStatus._REPORT_NOT_ANALYTICS);
                break;
            default:
                throw new IllegalArgumentException("Invalid PageType: " + type);
        }

        Report report = reportRepository.findById(reportId).orElseThrow(() -> new ReportHandler(ErrorStatus._REPORT_NOT_FOUND));

        return reportRepository.findByReportAndMember(report.getId(), member.getId()).orElseThrow(() -> new ReportHandler(ErrorStatus._REPORT_NOT_MEMBER));
    }
    @Override
    @Transactional
    public ReportResDto.deleteReport deleteReport(Member member, Long reportId) {
        reportRepository.findByReportAndMember(reportId, member.getId())
                .ifPresent(r -> {
                    checkPending(r);
                    reportDeleteService.deleteExistingReport(r, r.getVideo(), member, DeleteType.USER_REQUEST);
                });

        return new ReportResDto.deleteReport(reportId);
    }

    @Override
    @Transactional(readOnly = true)
	public Page<ReportResDTO.ReportBrief> getChannelReportListByType(Long channelId, VideoType type, int page,
		int size) {
		Pageable pageable= PageRequest.of(page-1,size);
		Page<Report> reports;
		if(VideoType.SHORTS.equals(type))
			reports=reportRepository.findByVideoChannelIdAndVideoVideoCategoryOrderByUpdatedAtDesc(channelId,VideoCategory.SHORTS,pageable);
		else
			reports=reportRepository.findByVideoChannelIdAndVideoVideoCategoryNotOrderByUpdatedAtDesc(channelId,VideoCategory.SHORTS,pageable);

        Channel channel = channelRepository.findById(channelId).orElseThrow(() -> new ChannelHandler(ErrorStatus._CHANNEL_NOT_FOUND));

        return reports.map(report -> ReportResDTO.ReportBrief.from(report, channel));

    }

    @Override
    @Transactional
    public ReportResDto.createReport createReport(Member member, Long videoId, LocalDate startDate, LocalDate endDate) {

        // Redis를 이용한 중복 클릭(Race Condition) 방지 (5초 락)
        String lockKey = generateLockKey(member.getId(), videoId);
        checkRaceCondition(lockKey);
        // 락 해제는 트랜잭션 커밋/롤백 완료 후 수행 — 커밋 전 해제로 인한 중복 생성 빈틈 방지
        releaseLockAfterTransaction(lockKey);

        // 이번달 멤버가 분석한 리포트 개수 조회
        if (!member.getPlan().equals(SubscriptionPlan.ADMIN)) {
            long currentCount = this.countMonthlyReports(member);
            member.checkReportCredit(currentCount);
        }

        // 요청 영상 존재 여부 확인
        if (!videoRepository.existsById(videoId)) {
            throw new VideoHandler(ErrorStatus._VIDEO_NOT_FOUND);
        }

        // 요청 영상의 주인인지 확인
        Video video = videoRepository.findByIdWithMemberId(videoId, member.getId())
                .orElseThrow(() -> new VideoHandler(ErrorStatus._VIDEO_NOT_MEMBER));

        // 직전(가장 최근) 리포트 조회 — 아직 생성 중(PENDING)이면 중복 요청 거절,
        // 아니면 해당 리포트 ID를 AI 비교분석용 previousReportId로 사용
        Report previousReport = reportRepository
                .findFirstByVideo_IdAndVideo_Channel_Member_IdOrderByCreatedAtDesc(videoId, member.getId())
                .orElse(null);
        if (previousReport != null) {
            checkPending(previousReport);
        }
        Long previousReportId = previousReport != null ? previousReport.getId() : null;

        // redis에서 구글 토큰 가져오기 -> 2분 보다 적으면 에러 반환
        Long ttl = redisUtil.getGoogleAccessTokenExpire(member.getId());
        log.info("리포트 분석 전, 구글 토큰 TTL (초): {}", ttl);
        if (ttl <= 120) {
            throw new ReportHandler(ErrorStatus._TOKEN_EXPIRED);
        }
        String googleAccessToken = redisUtil.getGoogleAccessToken(member.getId());

        // Report, Task 생성 (DB 소유권 Spring)
        Report report = reportRepository.save(Report.builder()
                .video(video)
                .startDate(startDate)
                .endDate(endDate)
                .build());
        Task task = taskRepository.save(Task.builder()
                .report(report)
                .overviewStatus(TaskStatus.PENDING)
                .analysisStatus(TaskStatus.PENDING)
                .ideaStatus(TaskStatus.COMPLETED)
                .build());

        // Kafka 메시지 발행 — 트랜잭션 커밋 후 전송
        kafkaMessageProducer.sendReportMessagesAfterCommit(new ReportPublishCommand(
                task.getId(), report.getId(), googleAccessToken, member.getId(), startDate, endDate, previousReportId
        ));

        return new ReportResDto.createReport(report.getId(), video.getId());
    }

    private Long countMonthlyReports(Member member) {
        LocalDateTime startOfMonth = LocalDate.now().withDayOfMonth(1).atStartOfDay();
        long logCount = reportLogRepository.countMonthlyReports(member.getId(), startOfMonth);
        long reportCount = reportRepository.countMonthlyReports(member.getId(), startOfMonth);
        return logCount + reportCount;
    }

    // 레이스 컨디션 방지
    private void checkRaceCondition(String lockKey) {
        Boolean isLocked = redisUtil.setIfAbsent(lockKey, "LOCKED", 5L);

        if (isLocked == null || !isLocked) {
            throw new ReportHandler(ErrorStatus._REPORT_ALREADY_GENERATING);
        }
    }

    // lock key
    private String generateLockKey(Long memberId, Long videoId) {
        return "REPORT_CREATE_LOCK:" + memberId + ":" + videoId;
    }

    // 트랜잭션 커밋/롤백 완료 후 Redis 락 해제 (활성 트랜잭션이 없으면 즉시 해제)
    private void releaseLockAfterTransaction(String lockKey) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    redisUtil.deleteData(lockKey);
                }
            });
        } else {
            redisUtil.deleteData(lockKey);
        }
    }

    // 기존 리포트가 존재한다면, 현재 생성 중(PENDING)인지 확인
    private void checkPending(Report report) {
        Optional<Task> existingTaskOpt = taskRepository.findByReportId(report.getId());

        if (existingTaskOpt.isPresent()) {
            Task task = existingTaskOpt.get();
            // Task 상태 중 하나라도 PENDING이면 생성 중으로 판단
            if (isTaskInProgress(task)) {
                log.warn("리포트 생성 중복 요청 거절 - Video: {}", report.getVideo().getId());
                throw new ReportHandler(ErrorStatus._REPORT_ALREADY_GENERATING);
            }
        }
    }

    // task pending 확인
    private boolean isTaskInProgress(Task task) {
        return task.getOverviewStatus() == TaskStatus.PENDING ||
                task.getAnalysisStatus() == TaskStatus.PENDING ||
                task.getIdeaStatus() == TaskStatus.PENDING;
    }

    @Override
    @Transactional(readOnly = true)
    public ReportResDto.ReportListRes getReportListByVideo(Member member, Long videoId, int page, int size) {
        if (!videoRepository.existsById(videoId)) {
            throw new VideoHandler(ErrorStatus._VIDEO_NOT_FOUND);
        }
        videoRepository.findByIdWithMemberId(videoId, member.getId())
                .orElseThrow(() -> new VideoHandler(ErrorStatus._VIDEO_NOT_MEMBER));

        Pageable pageable = PageRequest.of(page - 1, size);
        Page<ReportRepository.ReportListItem> reportPage =
                reportRepository.findReportListByVideoAndMember(videoId, member.getId(), pageable);
        return ReportConverter.toReportListRes(reportPage, page, size);
    }
}
