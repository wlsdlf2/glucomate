package com.glucomate.insight.application;

import java.util.concurrent.TimeUnit;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 인사이트 주기 작업. 테스트에서는 꺼 두고 InsightRecomputeService를 직접 부른다 */
@Component
@ConditionalOnProperty(name = "glucomate.scheduling.enabled", havingValue = "true")
class InsightJobs {

	private final InsightRecomputeService recompute;

	InsightJobs(InsightRecomputeService recompute) {
		this.recompute = recompute;
	}

	@Scheduled(fixedDelayString = "${glucomate.insight.recompute-poll-seconds}", timeUnit = TimeUnit.SECONDS)
	void runDue() {
		recompute.runDue();
	}

	@Scheduled(cron = "${glucomate.insight.full-recompute-cron}", zone = "UTC")
	void enqueueAll() {
		recompute.enqueueAll();
	}

}
