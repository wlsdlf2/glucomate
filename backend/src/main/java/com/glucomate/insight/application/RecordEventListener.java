package com.glucomate.insight.application;

import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

import com.glucomate.record.ExerciseRecorded;
import com.glucomate.record.GlucoseRecorded;
import com.glucomate.record.MealPaired;
import com.glucomate.record.MealRecorded;
import com.glucomate.record.RecordDeleted;
import com.glucomate.record.RecordUpdated;

/** 기록이 바뀌면 그 사용자의 인사이트 재계산을 요청한다 (계산은 묶어서 나중에) */
@Component
class RecordEventListener {

	private final InsightRecomputeService recompute;

	RecordEventListener(InsightRecomputeService recompute) {
		this.recompute = recompute;
	}

	@ApplicationModuleListener
	void on(GlucoseRecorded event) {
		recompute.request(event.userId());
	}

	@ApplicationModuleListener
	void on(MealRecorded event) {
		recompute.request(event.userId());
	}

	@ApplicationModuleListener
	void on(ExerciseRecorded event) {
		recompute.request(event.userId());
	}

	@ApplicationModuleListener
	void on(MealPaired event) {
		recompute.request(event.userId());
	}

	@ApplicationModuleListener
	void on(RecordUpdated event) {
		recompute.request(event.userId());
	}

	@ApplicationModuleListener
	void on(RecordDeleted event) {
		recompute.request(event.userId());
	}

}
