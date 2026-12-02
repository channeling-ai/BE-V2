package channeling.be.domain.idea.application;

import channeling.be.domain.channel.domain.Channel;
import channeling.be.domain.channel.domain.repository.ChannelRepository;
import channeling.be.domain.idea.domain.Idea;
import channeling.be.domain.idea.domain.event.IdeaDeletedEvent;
import channeling.be.domain.idea.domain.repository.IdeaRepository;
import channeling.be.domain.idea.presentation.IdeaConverter;
import channeling.be.domain.idea.presentation.IdeaReqDto;
import channeling.be.domain.idea.presentation.IdeaResDto;
import channeling.be.domain.log.repository.IdeaLogRepository;
import channeling.be.domain.member.domain.Member;
import channeling.be.domain.member.domain.SubscriptionPlan;
import channeling.be.global.infrastructure.llm.LlmResDto;
import channeling.be.global.infrastructure.llm.LlmServerUtil;
import channeling.be.response.exception.handler.IdeaHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static channeling.be.response.code.status.ErrorStatus.*;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
@Slf4j
public class IdeaServiceImpl implements IdeaService {

    private final IdeaRepository ideaRepository;
    private final ChannelRepository channelRepository;
    private final LlmServerUtil llmServerUtil;
    private final IdeaLogRepository ideaLogRepository;
    private final ApplicationEventPublisher eventPublisher;


    @Override
    @Transactional
    public IdeaResDto.ChangeIdeaBookmarkRes changeIdeaBookmark(Long ideaId, Member loginMember) {
        //아이디어 조회
        Idea idea = ideaRepository.findWithVideoChannelMemberById(ideaId).orElseThrow(() -> new IdeaHandler(_IDEA_NOT_FOUND));
        //해당 아이디어가 로그인한 멤버의 아이디어인지 확인

        if (!idea.getChannel().getMember().getId().equals(loginMember.getId())) {
            throw new IdeaHandler(_IDEA_NOT_MEMBER);
        }
        //아이디어 북마크 수정 -> 더티체크
        return IdeaConverter.toChangeIdeaBookmarkres(ideaId, idea.switchBookMarked());
    }

    @Override
    public IdeaResDto.GetBookmarkedIdeaListRes getBookmarkedIdeaList(Member loginMember, int page, int size) {

        Pageable pageable = PageRequest.of(page - 1, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<Idea> ideaPage = ideaRepository.findIdeasByMemberId(loginMember.getId(), pageable);
        return IdeaConverter.toBookmarkedIdeaListRes(ideaPage, page, size);

    }

    @Override
    @Transactional
    public void deleteNotBookMarkedIdeas(Member loginMember) {
        List<Idea> ideas = ideaRepository.findByMemberWithoutBookmarked(loginMember.getId());
        log.info("아이디어 {}", ideas);

        ideas.forEach(idea -> eventPublisher.publishEvent(new IdeaDeletedEvent(idea)));
        ideaRepository.deleteAll(ideas);
        int deletedCount = ideas.size();

        log.info("Deleted {} unbookmarked ideas for memberId={}", deletedCount, loginMember.getId());
    }

    @Async("loginExecutor")
    @Override
    @Transactional
    public void deleteNotBookMarkedIdeasAsync(Member loginMember) {
        try {
            // 이벤트 발행을 위해 아이디어 먼저 조회
            List<Idea> ideas = ideaRepository.findByMemberWithoutBookmarked(loginMember.getId());

            // 각 아이디어에 대해 삭제 이벤트 발행
            ideas.forEach(idea -> eventPublisher.publishEvent(new IdeaDeletedEvent(idea)));

            // 아이디어 삭제
            ideaRepository.deleteAll(ideas);

            log.info("비동기 삭제 완료 - {} unbookmarked ideas for memberId={}", ideas.size(), loginMember.getId());
        } catch (Exception e) {
            log.error("비동기 아이디어 삭제 실패 - memberId: {}, error: {}", loginMember.getId(), e.getMessage(), e);
        }
    }

    @Override
    public List<LlmResDto.CreateIdeasResDto> createIdeas(IdeaReqDto.CreateIdeaReqDto dto, Member member) {

        if (!member.getPlan().equals(SubscriptionPlan.ADMIN)) {
            long currentCount = this.countMonthlyIdeas(member);
            member.checkIdeaCredit(currentCount);
        }

        Channel channel = channelRepository.findByMember(member)
                .orElseThrow(() -> new IdeaHandler(_CHANNEL_NOT_FOUND));

        log.info("아이디어 생성 요청 내용: {}", dto);

        return llmServerUtil.createIdeas(dto, channel);
    }

    @Override
    public IdeaResDto.IdeaListRes getIdeas(int page, int size, String sort, String keyword, Member loginMember) {
        Sort direction = "oldest".equals(sort)
                ? Sort.by(Sort.Direction.ASC, "createdAt", "id")
                : Sort.by(Sort.Direction.DESC, "createdAt", "id");
        Pageable pageable = PageRequest.of(page - 1, size, direction);

        String normalizedKeyword = (keyword == null || keyword.isBlank()) ? "" : keyword.trim();
        Page<Idea> ideas = ideaRepository.searchIdeas(loginMember.getId(), normalizedKeyword, pageable);
        return IdeaConverter.toIdeaListRes(ideas, page, size);
    }

    @Override
    public IdeaResDto.IdeaDetailRes getIdeaDetail(Long ideaId, Member loginMember) {
        Idea idea = ideaRepository.findWithVideoChannelMemberById(ideaId)
                .orElseThrow(() -> new IdeaHandler(_IDEA_NOT_FOUND));
        if (!idea.getChannel().getMember().getId().equals(loginMember.getId())) {
            throw new IdeaHandler(_IDEA_NOT_MEMBER);
        }
        return IdeaConverter.toIdeaDetailRes(idea);
    }

    private Long countMonthlyIdeas(Member member) {
        LocalDateTime startOfMonth = LocalDate.now().withDayOfMonth(1).atStartOfDay();
        long logCount = ideaLogRepository.countMonthlyIdeas(member.getId(), startOfMonth);
        long ideaCount = ideaRepository.countMonthlyIdeas(member.getId(), startOfMonth);
        return logCount + ideaCount;
    }
}
