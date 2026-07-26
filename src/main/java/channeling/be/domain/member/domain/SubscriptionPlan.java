package channeling.be.domain.member.domain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum SubscriptionPlan {

    FREE(2, 5, 0),
    BASIC(10, 30, 9900),        // 화면 표기: PRO
    ENTERPRISE(50, 150, 29900),
    ADMIN(Integer.MAX_VALUE, Integer.MAX_VALUE, 0);

    private final int reportLimit;
    private final int ideaLimit;
    private final int price;   // 월 구독료(원). FREE/ADMIN 은 0
}