package com.glucomate.reward.application;

import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

import com.glucomate.mission.MissionDayPerformed;
import com.glucomate.mission.MissionResultChecked;
import com.glucomate.reward.domain.RewardAction;
import com.glucomate.reward.domain.RewardReason;

/** 실험 행동에 별사탕을 준다 (실험 하루 +3: 하루 1회 · 상한 안, 결과 확인 +10: 상한 밖) */
@Component
class MissionRewardListener {

	private final RewardGrantService grants;

	MissionRewardListener(RewardGrantService grants) {
		this.grants = grants;
	}

	@ApplicationModuleListener
	void on(MissionDayPerformed event) {
		grants.grant(event.userId(),
				new RewardAction(RewardReason.MISSION_DAY, null, event.performedAt(), event.recordedAt(),
						event.receivedAt()),
				new RewardSource("MISSION", event.missionId(),
						"MISSION_DAY:" + event.missionId() + ":" + event.date()));
	}

	/** 끝난 실험의 결과를 처음 봤을 때 +10 (하루 상한 밖, 결과가 어떻든) */
	@ApplicationModuleListener
	void on(MissionResultChecked event) {
		grants.grant(event.userId(),
				new RewardAction(RewardReason.MISSION_RESULT, null, event.checkedAt(), event.checkedAt(),
						event.checkedAt()),
				new RewardSource("MISSION", event.missionId(), "MISSION_RESULT:" + event.missionId()));
	}

}
