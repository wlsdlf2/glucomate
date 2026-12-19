package com.glucomate.reward.application;

import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

import com.glucomate.record.ExerciseRecorded;
import com.glucomate.record.GlucoseRecorded;
import com.glucomate.record.MealPaired;
import com.glucomate.record.MealRecorded;
import com.glucomate.reward.domain.RewardAction;
import com.glucomate.reward.domain.RewardReason;

/** 기록 행동에 별사탕을 준다. 이벤트에는 혈당 수치가 없다 (보상은 행동에만) */
@Component
class RecordRewardListener {

	private final RewardGrantService grants;

	RecordRewardListener(RewardGrantService grants) {
		this.grants = grants;
	}

	@ApplicationModuleListener
	void on(GlucoseRecorded event) {
		if (!"FASTING".equals(event.context())) {
			return;
		}
		grants.grant(event.userId(), new RewardAction(RewardReason.FASTING_RECORDED, null, event.measuredAt(),
				event.recordedAt(), event.receivedAt()),
				new RewardSource("GLUCOSE", event.recordId(), "FASTING:" + event.recordId()));
	}

	@ApplicationModuleListener
	void on(MealRecorded event) {
		grants.grant(event.userId(), new RewardAction(RewardReason.MEAL_RECORDED, event.mealType(), event.eatenAt(),
				event.recordedAt(), event.receivedAt()),
				new RewardSource("MEAL", event.recordId(), "MEAL:" + event.recordId()));
	}

	@ApplicationModuleListener
	void on(MealPaired event) {
		grants.grant(event.userId(), new RewardAction(RewardReason.PAIR_COMPLETED, null, event.completedAt(),
				event.recordedAt(), event.receivedAt()),
				new RewardSource("MEAL", event.mealRecordId(), "PAIR:" + event.mealRecordId()));
	}

	@ApplicationModuleListener
	void on(ExerciseRecorded event) {
		grants.grant(event.userId(), new RewardAction(RewardReason.EXERCISE_RECORDED, null, event.startedAt(),
				event.recordedAt(), event.receivedAt()),
				new RewardSource("EXERCISE", event.recordId(), "EXERCISE:" + event.recordId()));
	}

}
