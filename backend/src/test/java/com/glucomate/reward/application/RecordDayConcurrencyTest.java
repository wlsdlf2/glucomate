package com.glucomate.reward.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import com.glucomate.reward.domain.RewardAction;
import com.glucomate.reward.domain.RewardReason;
import com.glucomate.support.IntegrationTest;
import com.glucomate.support.TestClock;
import com.glucomate.support.TestUsers;

@IntegrationTest
@AutoConfigureMockMvc
@DisplayName("기록한 날 · 주간 목표 동시 처리")
class RecordDayConcurrencyTest {

	/** 2026-12-16(수) 서울 09:00 */
	static final Instant WEDNESDAY = Instant.parse("2026-12-16T00:00:00Z");

	@Autowired
	MockMvc mockMvc;

	@Autowired
	TestClock clock;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	RecordDayService days;

	@Test
	@DisplayName("서로 다른 날의 기록이 동시에 처리돼도 세 번째 날이 되면 주간 목표를 놓치지 않는다 (오프라인 기록을 한꺼번에 보낼 때)")
	void concurrentDays() throws Exception {
		clock.setInstant(WEDNESDAY);
		for (int round = 0; round < 5; round++) {
			long userId = newUser();
			// 월요일은 이미 기록함
			days.recorded(userId, action(WEDNESDAY.minus(Duration.ofHours(47))));

			// 화요일 · 수요일 기록이 동시에
			var start = new CountDownLatch(1);
			var tuesday = action(WEDNESDAY.minus(Duration.ofHours(23)));
			var wednesday = action(WEDNESDAY.minusSeconds(60));
			try (var pool = Executors.newFixedThreadPool(2)) {
				var futures = List.of(tuesday, wednesday).stream().map(a -> pool.submit(() -> {
					start.await();
					days.recorded(userId, a);
					return null;
				})).toList();
				start.countDown();
				for (var f : futures) {
					f.get();
				}
			}

			assertThat(jdbc.queryForObject(
					"select count(*) from reward_ledger where user_id = ? and idempotency_key = 'WEEKLY:2026-W51'",
					Integer.class, userId))
				.as("round %d", round)
				.isEqualTo(1);
		}
	}

	RewardAction action(Instant at) {
		return new RewardAction(RewardReason.EXERCISE_RECORDED, null, at, at, WEDNESDAY);
	}

	long newUser() throws Exception {
		new TestUsers(mockMvc).consented("fake-" + UUID.randomUUID());
		return jdbc.queryForObject("select max(id) from users", Long.class);
	}

}
