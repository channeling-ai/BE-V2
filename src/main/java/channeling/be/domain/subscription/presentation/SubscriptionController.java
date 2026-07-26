package channeling.be.domain.subscription.presentation;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import channeling.be.domain.auth.annotation.LoginMember;
import channeling.be.domain.member.domain.Member;
import channeling.be.domain.subscription.application.SubscriptionService;
import channeling.be.domain.subscription.domain.BillingCycle;
import channeling.be.domain.subscription.domain.SubscribablePlan;
import channeling.be.response.exception.handler.ApiResponse;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
@RestController
@RequestMapping("/subscriptions")
public class SubscriptionController implements SubscriptionSwagger {

    private final SubscriptionService subscriptionService;

    @Override
    @PostMapping
    public ApiResponse<SubscriptionResDto.SubscribeRes> subscribe(
            @RequestBody SubscriptionReqDto.SubscribeReq req,
            @LoginMember Member loginMember) {
        return ApiResponse.onSuccess(
                SubscriptionResDto.SubscribeRes.from(subscriptionService.subscribe(req, loginMember)));
    }

    @Override
    @DeleteMapping
    public ApiResponse<SubscriptionResDto.CancelRes> cancel(@LoginMember Member loginMember) {
        return ApiResponse.onSuccess(
                SubscriptionResDto.CancelRes.of(subscriptionService.cancel(loginMember)));
    }

    @Override
    @GetMapping("/me")
    public ApiResponse<SubscriptionResDto.SubscriptionPageRes> getSubscriptionPage(@LoginMember Member loginMember) {
        return ApiResponse.onSuccess(subscriptionService.getSubscriptionPage(loginMember));
    }

    @Override
    @GetMapping("/change/preview")
    public ApiResponse<SubscriptionResDto.PlanChangeRes> previewPlanChange(
            @RequestParam SubscribablePlan targetPlan,
            @RequestParam BillingCycle targetCycle,
            @LoginMember Member loginMember) {
        return ApiResponse.onSuccess(SubscriptionResDto.PlanChangeRes.from(
                subscriptionService.previewPlanChange(targetPlan.toPlan(), targetCycle, loginMember.getId())));
    }
}
