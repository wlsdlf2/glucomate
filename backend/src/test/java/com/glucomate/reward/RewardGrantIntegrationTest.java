package com.glucomate.reward;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;

import org.awaitility.Awaitility;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import com.glucomate.reward.application.RewardGrantService;
import com.glucomate.reward.application.RewardSource;
import com.glucomate.reward.domain.RewardAction;
import com.glucomate.reward.domain.RewardReason;
import com.glucomate.support.IntegrationTest;
import com.glucomate.support.TestClock;
import com.glucomate.support.TestUsers;
import com.jayway.jsonpath.JsonPath;

@IntegrationTest
@AutoConfigureMockMvc
@DisplayName("별사탕 지급 (지갑 · 원장)")
class RewardGrantIntegrationTest {

	/** 서울 2026-12-16 09:00 */
	static final Instant NOW = Instant.parse("2026-12-16T00:00:00Z");

	static final int WELCOME = 10;

	@Autowired
	MockMvc mockMvc;

	@Autowired
	TestClock clock;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	RewardGrantService grants;

	String access;

	long userId;

	@BeforeEach
	void setUp() throws Exception {
		clock.setInstant(NOW);
		access = new TestUsers(mockMvc).consented();
		long glucose = post("/glucose-records", glucoseJson("OTHER", "2026-12-15T22:00:00Z"));
		userId = jdbc.queryForObject("select user_id from glucose_records where id = ?", Long.class, glucose);
		// 필수 동의를 마치면 받는 시작 선물(+10, 상한 밖)이 들어온 뒤에 시작한다
		awaitLedger("WELCOME");
	}

	@Nested
	@DisplayName("기록 이벤트로 지급")
	class FromRecords {

		@Test
		@DisplayName("공복 혈당을 기록하면 공복 +2가 원장에 들어가고 잔액이 2가 된다")
		void fasting() throws Exception {
			long id = post("/glucose-records", glucoseJson("FASTING", "2026-12-15T23:00:00Z"));

			var row = awaitLedger("FASTING:" + id);
			assertThat(row).containsEntry("amount", 2)
				.containsEntry("reason", "FASTING_RECORDED")
				.containsEntry("source_type", "GLUCOSE")
				.containsEntry("source_id", id)
				.containsEntry("local_date", java.sql.Date.valueOf(LocalDate.of(2026, 12, 16)));
			assertThat(balance()).isEqualTo(2);
		}

		@Test
		@DisplayName("식사를 기록하면 +2, 간식은 지급하지 않는다")
		void mealsButNotSnack() throws Exception {
			long snack = post("/meal-records", mealJson("SNACK", "2026-12-15T22:30:00Z"));
			long lunch = post("/meal-records", mealJson("LUNCH", "2026-12-15T23:00:00Z"));

			assertThat(awaitLedger("MEAL:" + lunch)).containsEntry("amount", 2).containsEntry("reason", "MEAL_RECORDED");
			assertThat(ledgerCount("MEAL:" + snack)).isZero();
		}

		@Test
		@DisplayName("식후 혈당으로 짝이 생기면 짝 +3 (PAIR:식사 ID)")
		void pair() throws Exception {
			long meal = post("/meal-records", mealJson("BREAKFAST", "2026-12-15T22:00:00Z"));
			post("/glucose-records", glucoseJson("AFTER_MEAL", "2026-12-15T23:50:00Z"));

			assertThat(awaitLedger("PAIR:" + meal)).containsEntry("amount", 3)
				.containsEntry("reason", "PAIR_COMPLETED")
				.containsEntry("source_type", "MEAL");
		}

		@Test
		@DisplayName("운동을 기록하면 +1, 공복이 아닌 혈당은 공복 보상이 없다")
		void exerciseAndNonFasting() throws Exception {
			long glucose = post("/glucose-records", glucoseJson("BEDTIME", "2026-12-15T22:30:00Z"));
			long exercise = post("/exercise-records", """
					{"clientRequestId": "%s", "kind": "WALK", "startedAt": "2026-12-15T23:00:00Z", "durationMin": 20,
					 "intensity": "LIGHT"}""".formatted(UUID.randomUUID()));

			assertThat(awaitLedger("EXERCISE:" + exercise)).containsEntry("amount", 1);
			assertThat(ledgerCount("FASTING:" + glucose)).isZero();
		}

	}

	@Nested
	@DisplayName("원장 규칙")
	class Ledger {

		@Test
		@DisplayName("같은 멱등 키로 두 번 와도(이벤트 재전달) 원장은 한 줄이고 두 번째는 0개")
		void idempotent() {
			assertThat(grant(fasting(NOW), "FASTING:1")).isEqualTo(2);
			assertThat(grant(fasting(NOW), "FASTING:1")).isZero();

			assertThat(ledgerCount("FASTING:1")).isEqualTo(1);
			assertThat(balance()).isEqualTo(2);
		}

		@Test
		@DisplayName("동시에 여러 지급이 와도 하루 상한 15개를 넘지 않고, 잔액은 원장 합과 같다")
		void concurrentCap() throws Exception {
			var tasks = new ArrayList<Callable<Integer>>();
			for (int i = 0; i < 10; i++) {
				var key = "MEAL:" + (100 + i);
				var action = new RewardAction(RewardReason.MEAL_RECORDED, "M" + i, NOW, NOW, NOW);
				tasks.add(() -> grant(action, key));
			}
			try (var pool = Executors.newFixedThreadPool(10)) {
				int total = 0;
				for (var f : pool.invokeAll(tasks)) {
					total += f.get();
				}
				assertThat(total).isEqualTo(15);
			}

			assertThat(balance()).isEqualTo(15).isEqualTo(ledgerSum());
		}

		@Test
		@DisplayName("하루는 행동 시각의 사용자 현지 날짜: 서울 자정 전후 공복은 각각 받는다")
		void localDateOfAction() {
			var lateNight = Instant.parse("2026-12-15T14:50:00Z"); // 서울 12-15 23:50
			var afterMidnight = Instant.parse("2026-12-15T15:10:00Z"); // 서울 12-16 00:10

			assertThat(grant(new RewardAction(RewardReason.FASTING_RECORDED, null, lateNight, lateNight, NOW),
					"FASTING:11"))
				.isEqualTo(2);
			assertThat(grant(fasting(afterMidnight), "FASTING:12")).isEqualTo(2);
			assertThat(localDateOf("FASTING:12")).isEqualTo(LocalDate.of(2026, 12, 16));
		}

		@Test
		@DisplayName("짝 완성은 기본(측정 빈도 '하루 1~2회') 1끼니분, '하루 3회 이상'이면 3끼니분")
		void pairLimitByFrequency() {
			var pair = new RewardAction(RewardReason.PAIR_COMPLETED, null, NOW, NOW, NOW);
			assertThat(grant(pair, "PAIR:1")).isEqualTo(3);
			assertThat(grant(pair, "PAIR:2")).isZero();

			jdbc.update("update user_profiles set measure_frequency = 'DAILY_3_PLUS' where user_id = ?", userId);

			assertThat(grant(pair, "PAIR:3")).isEqualTo(3);
			assertThat(grant(pair, "PAIR:4")).isEqualTo(3);
			assertThat(grant(pair, "PAIR:5")).isZero();
		}

	}

	RewardAction fasting(Instant at) {
		return new RewardAction(RewardReason.FASTING_RECORDED, null, at, at, NOW);
	}

	int grant(RewardAction action, String key) {
		var colon = key.indexOf(':');
		return grants.grant(userId, action, new RewardSource("TEST", Long.parseLong(key.substring(colon + 1)), key));
	}

	Map<String, Object> awaitLedger(String key) {
		Awaitility.await().atMost(Duration.ofSeconds(5)).until(() -> ledgerCount(key) == 1);
		return jdbc.queryForMap("select * from reward_ledger where user_id = ? and idempotency_key = ?", userId, key);
	}

	int ledgerCount(String key) {
		return jdbc.queryForObject("select count(*) from reward_ledger where user_id = ? and idempotency_key = ?",
				Integer.class, userId, key);
	}

	LocalDate localDateOf(String key) {
		return jdbc.queryForObject("select local_date from reward_ledger where user_id = ? and idempotency_key = ?",
				LocalDate.class, userId, key);
	}

	/** 시작 선물을 뺀 잔액 */
	int balance() {
		List<Integer> rows = jdbc.queryForList("select balance from user_wallets where user_id = ?", Integer.class,
				userId);
		return (rows.isEmpty() ? 0 : rows.getFirst()) - WELCOME;
	}

	/** 시작 선물을 뺀 원장 합 */
	int ledgerSum() {
		return jdbc.queryForObject("select coalesce(sum(amount), 0) from reward_ledger where user_id = ?",
				Integer.class, userId) - WELCOME;
	}

	static String glucoseJson(String context, String measuredAt) {
		return """
				{"clientRequestId": "%s", "valueMgDl": 120, "measuredAt": "%s", "context": "%s"}"""
			.formatted(UUID.randomUUID(), measuredAt, context);
	}

	static String mealJson(String mealType, String eatenAt) {
		return """
				{"clientRequestId": "%s", "mealType": "%s", "eatenAt": "%s"}""".formatted(UUID.randomUUID(), mealType,
				eatenAt);
	}

	long post(String path, String json) throws Exception {
		var body = mockMvc
			.perform(MockMvcRequestBuilders.post(path)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
				.contentType(MediaType.APPLICATION_JSON)
				.content(json))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		return ((Number) JsonPath.read(body, "$.id")).longValue();
	}

}
