package com.glucomate.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;

@IntegrationTest
@DisplayName("통합 테스트의 Clock은")
// 아래 두 테스트는 '테스트마다 초기화'를 확인하려고 일부러 순서를 정한다. 다른 테스트는 순서에 의존하지 않는다.
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class TestClockIntegrationTest {

	@Autowired
	Clock clock;

	@Test
	@Order(1)
	@DisplayName("TestClock이 주입되고 기본 시각에서 시작한다")
	void injectsTestClockAtDefaultInstant() {
		assertThat(clock).isInstanceOf(TestClock.class);
		assertThat(clock.instant()).isEqualTo(TestClock.DEFAULT_INSTANT);

		((TestClock) clock).advance(Duration.ofHours(5));
	}

	@Test
	@Order(2)
	@DisplayName("앞 테스트에서 시간을 옮겨도 다음 테스트는 기본 시각에서 다시 시작한다")
	void resetsBetweenTests() {
		assertThat(clock.instant()).isEqualTo(TestClock.DEFAULT_INSTANT);
	}

}
