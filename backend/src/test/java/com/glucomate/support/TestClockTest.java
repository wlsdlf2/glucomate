package com.glucomate.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("TestClock은")
class TestClockTest {

	static final Instant START = Instant.parse("2026-12-16T00:00:00Z");

	@Test
	@DisplayName("정한 시각에 멈춰 있어 여러 번 물어도 같은 시각을 돌려준다")
	void staysAtGivenInstant() {
		var clock = TestClock.at(START);

		assertThat(clock.instant()).isEqualTo(START);
		assertThat(clock.instant()).isEqualTo(START);
	}

	@Test
	@DisplayName("advance 하면 그만큼 시각이 흐른다")
	void advancesByDuration() {
		var clock = TestClock.at(START);

		clock.advance(Duration.ofMinutes(151));

		assertThat(clock.instant()).isEqualTo(START.plus(Duration.ofMinutes(151)));
	}

	@Test
	@DisplayName("setInstant 하면 그 시각으로 옮겨간다")
	void movesToGivenInstant() {
		var clock = TestClock.at(START);
		var later = Instant.parse("2026-12-17T08:00:00Z");

		clock.setInstant(later);

		assertThat(clock.instant()).isEqualTo(later);
	}

	@Test
	@DisplayName("타임존은 DB와 같은 UTC다")
	void zoneIsUtc() {
		assertThat(TestClock.at(START).getZone()).isEqualTo(ZoneOffset.UTC);
	}

	@Test
	@DisplayName("다른 타임존으로 바꿔도 같은 순간을 가리킨다 (서울 09:00 = UTC 00:00)")
	void withZoneKeepsInstant() {
		var seoul = TestClock.at(START).withZone(ZoneId.of("Asia/Seoul"));

		assertThat(seoul.instant()).isEqualTo(START);
		assertThat(seoul.getZone()).isEqualTo(ZoneId.of("Asia/Seoul"));
	}

	@Test
	@DisplayName("reset 하면 기본 시각으로 돌아간다")
	void resetsToDefault() {
		var clock = TestClock.at(START);
		clock.advance(Duration.ofDays(3));

		clock.reset();

		assertThat(clock.instant()).isEqualTo(TestClock.DEFAULT_INSTANT);
	}

}
