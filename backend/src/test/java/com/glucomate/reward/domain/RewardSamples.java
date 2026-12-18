package com.glucomate.reward.domain;

import java.time.Duration;

/** 설정값 표 5절 기본값 (테스트용). 운영 값은 application.yml의 glucomate.reward.* */
final class RewardSamples {

	static final RewardSettings SETTINGS = settingsWithDailyCap(15);

	static RewardSettings settingsWithDailyCap(int dailyCap) {
		return new RewardSettings(2, 2, 3, 1, 1, 3, 10, 5, 10, dailyCap, Duration.ofHours(24), Duration.ofDays(7), 3);
	}

	private RewardSamples() {
	}

}
