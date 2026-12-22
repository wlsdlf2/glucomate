package com.glucomate.common.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@DisplayName("요청 횟수 제한 규칙")
class RateLimiterTest {

	static final Instant T0 = Instant.parse("2026-12-16T00:00:00Z");

	/** 1분에 3번 = 20초마다 한 번씩 다시 참 */
	final RateLimiter limiter = new RateLimiter(3, Duration.ofMinutes(1), 100);

	@Test
	@DisplayName("한도까지는 몰아서 보내도 받고, 하나 더 보내면 거절한다")
	void limit() {
		use("a", 3, T0);

		assertThat(limiter.tryAcquire("a", T0)).contains(Duration.ofSeconds(20));
	}

	@ParameterizedTest(name = "거절된 뒤 {0}ms가 지나면 받는지: {1}")
	@CsvSource({ "19999, false", "20000, true" })
	@DisplayName("알려 준 시간만큼 기다리면 다시 한 번 보낼 수 있다")
	void refill(long millis, boolean allowed) {
		use("a", 3, T0);

		assertThat(limiter.tryAcquire("a", T0.plusMillis(millis)).isEmpty()).isEqualTo(allowed);
	}

	@Test
	@DisplayName("거절된 요청은 기다리는 시간을 늘리지 않는다")
	void rejectedIsFree() {
		use("a", 3, T0);
		limiter.tryAcquire("a", T0.plusSeconds(5));
		limiter.tryAcquire("a", T0.plusSeconds(10));

		assertThat(limiter.tryAcquire("a", T0.plusSeconds(20))).isEmpty();
	}

	@Test
	@DisplayName("오래 쉬어도 한도보다 많이 쌓이지 않는다")
	void capped() {
		use("a", 3, T0);

		use("a", 3, T0.plus(Duration.ofDays(1)));

		assertThat(limiter.tryAcquire("a", T0.plus(Duration.ofDays(1)))).isPresent();
	}

	@Test
	@DisplayName("다른 사용자 · IP의 횟수와 섞이지 않는다")
	void separateKeys() {
		use("a", 3, T0);

		assertThat(limiter.tryAcquire("b", T0)).isEmpty();
	}

	@Test
	@DisplayName("시계가 뒤로 가도 막힌 채로 남지 않는다")
	void clockGoesBack() {
		use("a", 3, T0);
		limiter.tryAcquire("a", T0.minusSeconds(3600));

		assertThat(limiter.tryAcquire("a", T0.minusSeconds(3580))).isEmpty();
	}

	@Test
	@DisplayName("기억하는 수가 넘치면 가장 오래 쓰지 않은 것부터 잊는다 (메모리가 계속 늘지 않게)")
	void evictsOldest() {
		var small = new RateLimiter(1, Duration.ofMinutes(1), 2);
		small.tryAcquire("a", T0);
		small.tryAcquire("b", T0);
		small.tryAcquire("a", T0);
		small.tryAcquire("c", T0);

		assertThat(small.tryAcquire("a", T0)).isPresent();
		assertThat(small.size()).isEqualTo(2);
		assertThat(small.tryAcquire("b", T0)).isEmpty();
	}

	void use(String key, int times, Instant at) {
		for (int i = 0; i < times; i++) {
			assertThat(limiter.tryAcquire(key, at)).as("%d번째", i + 1).isEmpty();
		}
	}

}
