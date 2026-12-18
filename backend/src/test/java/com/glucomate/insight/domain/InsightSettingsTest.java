package com.glucomate.insight.domain;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("인사이트 기준값 검증 (잘못된 설정이면 앱이 뜨지 않는다)")
class InsightSettingsTest {

	static InsightSettings with(int windowDays, int minSamples, int lowMaxG, int mediumMaxG, List<Integer> slots,
			int fastingPeriodDays) {
		return new InsightSettings(windowDays, minSamples, minSamples, minSamples, minSamples, minSamples, minSamples,
				minSamples, lowMaxG, mediumMaxG, slots, 20, fastingPeriodDays);
	}

	@Test
	@DisplayName("기간 · 최소 표본은 1 이상, 탄수 구간은 적게 < 보통, 시간대는 0시로 시작하는 오름차순 4개")
	void invalid() {
		var slots = List.of(0, 6, 12, 18);
		assertThatThrownBy(() -> with(0, 5, 45, 75, slots, 7)).isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> with(30, 0, 45, 75, slots, 7)).isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> with(30, 5, 75, 75, slots, 7)).isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> with(30, 5, 45, 75, List.of(0, 12, 6, 18), 7))
			.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> with(30, 5, 45, 75, List.of(1, 6, 12, 18), 7))
			.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> with(30, 5, 45, 75, slots, 0)).isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> with(10, 5, 45, 75, slots, 7)).isInstanceOf(IllegalArgumentException.class);
	}

}
