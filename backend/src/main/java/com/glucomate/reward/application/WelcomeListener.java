package com.glucomate.reward.application;

import java.time.Clock;

import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

import com.glucomate.reward.domain.RewardAction;
import com.glucomate.reward.domain.RewardReason;
import com.glucomate.user.OnboardingCompleted;

/** 시작 선물: 온보딩을 처음 마쳤을 때 (같은 키라 한 번만) */
@Component
class WelcomeListener {

	private final RewardGrantService grants;

	private final Clock clock;

	WelcomeListener(RewardGrantService grants, Clock clock) {
		this.grants = grants;
		this.clock = clock;
	}

	@ApplicationModuleListener
	void on(OnboardingCompleted event) {
		var now = clock.instant();
		grants.grant(event.userId(), new RewardAction(RewardReason.WELCOME, null, now, now, now),
				new RewardSource("USER", event.userId(), "WELCOME"));
	}

}
