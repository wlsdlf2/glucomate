package com.glucomate.notification.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class FrequencyRulesTest {

	static final Instant NOW = Instant.parse("2026-12-15T22:30:00Z");

	static final FrequencyRules RULES = new FrequencyRules(5, Duration.ofHours(24), 2, 7);

	static FrequencyRules.Sent sent(Duration ago, boolean answered) {
		return new FrequencyRules.Sent(NOW.minus(ago), answered);
	}

	/** 최근 것부터 하루에 하나씩 응답 없는 알림 */
	static List<FrequencyRules.Sent> ignoredDays(int count) {
		var list = new ArrayList<FrequencyRules.Sent>();
		for (int d = 1; d <= count; d++) {
			list.add(sent(Duration.ofDays(d), false));
		}
		return list;
	}

	@ParameterizedTest(name = "보낸 지 {0}분 → 무응답 {1}번")
	@CsvSource({ "1439, 0", "1440, 1" })
	@DisplayName("보낸 지 24시간이 지나야 무응답으로 센다")
	void settled(long minutesAgo, int ignored) {
		assertThat(RULES.ignoredInARow(List.of(sent(Duration.ofMinutes(minutesAgo), false)), NOW)).isEqualTo(ignored);
	}

	@Test
	@DisplayName("가장 최근 응답 뒤의 무응답만 이어서 센다")
	void streak() {
		var alarms = new ArrayList<>(ignoredDays(3));
		alarms.add(sent(Duration.ofDays(4), true));
		alarms.add(sent(Duration.ofDays(5), false));

		assertThat(RULES.ignoredInARow(alarms, NOW)).isEqualTo(3);
	}

	@Test
	@DisplayName("24시간이 안 된 알림이라도 응답했으면 연속이 끊긴다")
	void answeredJustNow() {
		var alarms = new ArrayList<>(List.of(sent(Duration.ofMinutes(10), true)));
		alarms.addAll(ignoredDays(5));

		assertThat(RULES.ignoredInARow(alarms, NOW)).isZero();
	}

	@ParameterizedTest(name = "FULL에서 연속 {0}번 → {1}")
	@CsvSource({ "4, FULL", "5, HALF" })
	@DisplayName("연속 무응답이 5번이면 한 단계 줄인다")
	void reduce(int count, FrequencyLevel expected) {
		assertThat(RULES.next(FrequencyLevel.FULL, ignoredDays(count), NOW)).isEqualTo(expected);
	}

	@ParameterizedTest(name = "{0} → {1}")
	@CsvSource({ "WEEKLY, HALF", "HALF, FULL", "FULL, FULL" })
	@DisplayName("지난 조절 뒤 응답한 알림이 있으면 한 단계 복구한다")
	void restore(FrequencyLevel level, FrequencyLevel expected) {
		assertThat(RULES.next(level, List.of(sent(Duration.ofMinutes(10), true)), NOW)).isEqualTo(expected);
	}

	@ParameterizedTest(name = "{0}, 줄인 날부터 {1}일째 → {2}")
	@CsvSource({ "FULL, 1, true", "HALF, 0, true", "HALF, 1, false", "HALF, 2, true", "WEEKLY, 6, false",
			"WEEKLY, 7, true" })
	@DisplayName("절반은 이틀에 한 번, 주 1회는 7일에 한 번 보낸다")
	void sendsOn(FrequencyLevel level, int days, boolean sends) {
		var adjusted = LocalDate.of(2026, 12, 10);

		assertThat(RULES.sendsOn(level, adjusted, adjusted.plusDays(days))).isEqualTo(sends);
	}

	@Test
	@DisplayName("설정값이 맞지 않으면 시작하지 않는다")
	void invalid() {
		assertThatThrownBy(() -> new FrequencyRules(0, Duration.ofHours(24), 2, 7))
			.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> new FrequencyRules(5, Duration.ofHours(24), 7, 2))
			.isInstanceOf(IllegalArgumentException.class);
	}

}
