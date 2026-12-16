package com.glucomate.record.domain.pairing;

import java.time.Duration;

/**
 * 설정값 표(docs/notion/15) 1절의 페어링 값. 값을 바꿀 때는 표 → 이 파일 → 코드 순서로.
 */
final class PairingPolicyFixture {

	private PairingPolicyFixture() {
	}

	static PairingPolicy configTableDefaults() {
		return new PairingPolicy(
				Duration.ofMinutes(30),   // pairing.before-window-minutes
				Duration.ofMinutes(90),   // pairing.after-min-minutes
				Duration.ofMinutes(150),  // pairing.after-max-minutes
				Duration.ofMinutes(120),  // pairing.after-target-minutes
				true);                    // pairing.breakfast-use-fasting
	}

	static PairingPolicy withoutBreakfastFasting() {
		var defaults = configTableDefaults();
		return new PairingPolicy(defaults.beforeWindow(), defaults.afterMin(), defaults.afterMax(),
				defaults.afterTarget(), false);
	}
}
