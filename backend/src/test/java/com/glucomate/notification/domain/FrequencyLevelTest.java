package com.glucomate.notification.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class FrequencyLevelTest {

	static final int IGNORE_STREAK = 5;

	@ParameterizedTest(name = "{0}에서 연속 {1}회 무응답 → {2}")
	@CsvSource({ "FULL, 4, FULL", "FULL, 5, HALF", "HALF, 4, HALF", "HALF, 5, WEEKLY", "WEEKLY, 5, WEEKLY" })
	@DisplayName("같은 알림이 연속 5회 무응답이면 한 단계 줄이고, 4회면 줄이지 않는다")
	void afterIgnored(FrequencyLevel level, int ignored, FrequencyLevel expected) {
		assertThat(level.afterIgnored(ignored, IGNORE_STREAK)).isEqualTo(expected);
	}

	@ParameterizedTest(name = "{0}에서 응답 → {1}")
	@CsvSource({ "WEEKLY, HALF", "HALF, FULL", "FULL, FULL" })
	@DisplayName("다시 응답하면 한 단계씩 복구한다")
	void afterAnswered(FrequencyLevel level, FrequencyLevel expected) {
		assertThat(level.afterAnswered()).isEqualTo(expected);
	}

	@Test
	@DisplayName("빈도 조절 키: 끼니 확인은 끼니별, 복약 · 다시 시작 알림은 조절하지 않는다")
	void key() {
		assertThat(FrequencyLevel.keyOf(AlarmType.MEAL_CHECK, "BREAKFAST")).isEqualTo("MEAL_CHECK:BREAKFAST");
		assertThat(FrequencyLevel.keyOf(AlarmType.POST_MEAL, "DINNER")).isEqualTo("POST_MEAL");
		assertThat(FrequencyLevel.keyOf(AlarmType.MEDICATION, null)).isNull();
		assertThat(FrequencyLevel.keyOf(AlarmType.REENGAGE, null)).isNull();
	}

}
