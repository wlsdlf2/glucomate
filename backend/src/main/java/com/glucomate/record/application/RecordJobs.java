package com.glucomate.record.application;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 기록 주기 작업. 테스트에서는 꺼 두고 DeletedRecordPurge를 직접 부른다 */
@Component
@ConditionalOnProperty(name = "glucomate.scheduling.enabled", havingValue = "true")
class RecordJobs {

	private final DeletedRecordPurge purge;

	RecordJobs(DeletedRecordPurge purge) {
		this.purge = purge;
	}

	@Scheduled(cron = "${glucomate.record.purge-cron}", zone = "UTC")
	void purgeDeleted() {
		purge.run();
	}

}
