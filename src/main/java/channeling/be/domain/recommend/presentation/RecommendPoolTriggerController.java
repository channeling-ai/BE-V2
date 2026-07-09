package channeling.be.domain.recommend.presentation;

import channeling.be.domain.auth.annotation.LoginMember;
import channeling.be.domain.member.domain.Member;
import channeling.be.domain.member.domain.SubscriptionPlan;
import channeling.be.domain.recommend.application.RecommendPoolSyncService;
import channeling.be.response.code.status.ErrorStatus;
import channeling.be.response.exception.handler.MemberHandler;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// 배치 수동 트리거용 어드민 전용 엔드포인트
@Tag(name = "추천 리포트 - 배치 수동 트리거(어드민)", description = "channel_pool/pool_video를 채우는 배치를 크론 없이 즉시 실행. ADMIN 플랜 회원만 호출 가능")
@RestController
@RequestMapping("/internal/recommend-reports")
@RequiredArgsConstructor
public class RecommendPoolTriggerController {

    private final RecommendPoolSyncService recommendPoolSyncService;

    @Operation(
        summary = "카테고리별 인기영상 발굴 즉시 실행",
        description = "화이트리스트 카테고리마다 YouTube mostPopular를 조회해 channel_pool(채널)과 pool_video(source=RIVAL, 영상)을 upsert한다. "
            + "이미 있는 채널/영상이면 최신 스냅샷(조회수·제목 등)으로 갱신만 하고 새로 만들지 않는다."
    )
    @PostMapping("/discover")
    public String discover(@Parameter(hidden = true) @LoginMember Member loginMember) {
        requireAdmin(loginMember);
        recommendPoolSyncService.discover();
        return "discover done";
    }

    @Operation(
        summary = "구독자수 체급 분류 즉시 실행",
        description = "channel_pool에서 subscriber_count가 아직 비어있는(=discover로 새로 들어온) 채널만 골라 "
            + "YouTube channels.list로 구독자수를 채우고, 50만 명 이상이면 is_leader=true로 표시한다."
    )
    @PostMapping("/classify")
    public String classify(@Parameter(hidden = true) @LoginMember Member loginMember) {
        requireAdmin(loginMember);
        recommendPoolSyncService.classify();
        return "classify done";
    }

    @Operation(
        summary = "고아 채널 정리 즉시 실행",
        description = "RIVAL 영상 교체로 영상이 하나도 남지 않은 비리더(is_leader=false) 채널을 channel_pool에서 삭제한다. "
            + "discover 이후에 호출해야 의미가 있다."
    )
    @PostMapping("/cleanup-orphans")
    public String cleanupOrphans(@Parameter(hidden = true) @LoginMember Member loginMember) {
        requireAdmin(loginMember);
        recommendPoolSyncService.cleanupOrphans();
        return "cleanupOrphans done";
    }

    @Operation(
        summary = "리더 채널 최신영상 수집 즉시 실행",
        description = "is_leader=true 채널마다 YouTube activities.list로 최신 업로드 영상을 조회해 "
            + "pool_video(source=LEADER, 영상)을 upsert한다. 체급분류(classify)가 먼저 돌아 리더가 정해진 뒤 호출해야 의미가 있다."
    )
    @PostMapping("/leaders")
    public String collectLeaders(@Parameter(hidden = true) @LoginMember Member loginMember) {
        requireAdmin(loginMember);
        recommendPoolSyncService.collectLeaders();
        return "collectLeaders done";
    }

    private void requireAdmin(Member loginMember) {
        if (loginMember.getPlan() != SubscriptionPlan.ADMIN) {
            throw new MemberHandler(ErrorStatus._FORBIDDEN);
        }
    }
}
