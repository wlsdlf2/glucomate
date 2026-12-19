package com.glucomate.mission.application;

import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

import com.glucomate.record.ExerciseRecorded;
import com.glucomate.record.GlucoseRecorded;
import com.glucomate.record.MealPaired;
import com.glucomate.record.MealRecorded;
import com.glucomate.record.RecordDeleted;
import com.glucomate.record.RecordUpdated;

/** 기록이 생기거나 바뀌면 그 사용자의 진행 중 실험을 다시 계산한다 */
@Component
class MissionRecordListener {

	private final MissionProgressService progress;

	MissionRecordListener(MissionProgressService progress) {
		this.progress = progress;
	}

	@ApplicationModuleListener
	void on(GlucoseRecorded event) {
		progress.refresh(event.userId());
	}

	@ApplicationModuleListener
	void on(MealRecorded event) {
		progress.refresh(event.userId());
	}

	@ApplicationModuleListener
	void on(MealPaired event) {
		progress.refresh(event.userId());
	}

	@ApplicationModuleListener
	void on(ExerciseRecorded event) {
		progress.refresh(event.userId());
	}

	@ApplicationModuleListener
	void on(RecordUpdated event) {
		progress.refresh(event.userId());
	}

	@ApplicationModuleListener
	void on(RecordDeleted event) {
		progress.refresh(event.userId());
	}

}
