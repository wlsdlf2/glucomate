package com.glucomate.reward.application;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 별사탕 주기 작업. 테스트에서는 꺼 두고 WalletReconciliation을 직접 부른다 */
@Component
@ConditionalOnProperty(name = "glucomate.scheduling.enabled", havingValue = "true")
class RewardJobs {

	private final WalletReconciliation reconciliation;

	RewardJobs(WalletReconciliation reconciliation) {
		this.reconciliation = reconciliation;
	}

	@Scheduled(cron = "${glucomate.reward.reconcile-cron}", zone = "UTC")
	void reconcile() {
		reconciliation.run();
	}

}
