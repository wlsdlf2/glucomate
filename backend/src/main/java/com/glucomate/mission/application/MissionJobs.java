package com.glucomate.mission.application;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 실험 주기 작업. 테스트에서는 꺼 두고 MissionProgressService를 직접 부른다 */
@Component
@ConditionalOnProperty(name = "glucomate.scheduling.enabled", havingValue = "true")
class MissionJobs {

	private final MissionProgressService progress;

	MissionJobs(MissionProgressService progress) {
		this.progress = progress;
	}

	@Scheduled(cron = "${glucomate.mission.close-cron}", zone = "UTC")
	void closeEnded() {
		progress.closeEnded();
	}

}
