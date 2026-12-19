package com.glucomate.reward.application;

import java.time.Clock;

import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

import com.glucomate.reward.domain.RewardAction;
import com.glucomate.reward.domain.RewardReason;
import com.glucomate.user.RequiredConsentsCompleted;

/** 시작 선물: 남은 온보딩(묶음 4-8)이 생기기 전까지는 필수 동의를 마친 때를 온보딩 완료로 본다 */
@Component
class WelcomeListener {

	private final RewardGrantService grants;

	private final Clock clock;

	WelcomeListener(RewardGrantService grants, Clock clock) {
		this.grants = grants;
		this.clock = clock;
	}

	@ApplicationModuleListener
	void on(RequiredConsentsCompleted event) {
		var now = clock.instant();
		grants.grant(event.userId(), new RewardAction(RewardReason.WELCOME, null, now, now, now),
				new RewardSource("USER", event.userId(), "WELCOME"));
	}

}
