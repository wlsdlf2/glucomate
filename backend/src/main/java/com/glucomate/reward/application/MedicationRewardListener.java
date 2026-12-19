package com.glucomate.reward.application;

import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

import com.glucomate.medication.MedicationChecked;
import com.glucomate.reward.domain.RewardAction;
import com.glucomate.reward.domain.RewardReason;

/** 복약 체크에 별사탕을 준다 (시점마다 하루 1회, 먹었어요 · 못 먹었어요 모두) */
@Component
class MedicationRewardListener {

	private final RewardGrantService grants;

	MedicationRewardListener(RewardGrantService grants) {
		this.grants = grants;
	}

	@ApplicationModuleListener
	void on(MedicationChecked event) {
		grants.grant(event.userId(),
				new RewardAction(RewardReason.MEDICATION_CHECKED, null, event.checkedAt(), event.checkedAt(),
						event.checkedAt()),
				new RewardSource("MEDICATION", event.scheduleId(),
						"MEDICATION:" + event.scheduleId() + ":" + event.date()));
	}

}
