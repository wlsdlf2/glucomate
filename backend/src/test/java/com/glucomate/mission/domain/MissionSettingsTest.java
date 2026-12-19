package com.glucomate.mission.domain;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class MissionSettingsTest {

	@Test
	@DisplayName("목표 횟수가 실험 기간보다 길면 설정 오류")
	void targetLongerThanPeriod() {
		assertThatThrownBy(() -> new MissionSettings(2, 3, 7, 8, 2, 30, 3, 10, 60, 20, 70, 15, 120))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("default-target-count");
	}

	@Test
	@DisplayName("낮춘 목표 횟수가 기본 목표보다 크면 설정 오류")
	void lowFrequencyAboveDefault() {
		assertThatThrownBy(() -> new MissionSettings(2, 3, 7, 3, 4, 30, 3, 10, 60, 20, 70, 15, 120))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("low-frequency-target-count");
	}

	@Test
	@DisplayName("이른 저녁 기준 시각은 0~23")
	void cutoffHour() {
		assertThatThrownBy(() -> new MissionSettings(2, 3, 7, 3, 2, 30, 3, 10, 60, 24, 70, 15, 120))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("early-dinner-cutoff-hour");
	}

}
