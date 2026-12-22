package com.glucomate.reward;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import com.glucomate.reward.application.WalletReconciliation;
import com.glucomate.support.IntegrationTest;
import com.glucomate.support.TestClock;
import com.glucomate.support.TestUsers;
import com.jayway.jsonpath.JsonPath;

@IntegrationTest
@AutoConfigureMockMvc
@DisplayName("별사탕 API · 시작 선물 · 주간 목표")
class RewardApiIntegrationTest {

	/** 2026-12-14(월) 서울 09:00 */
	static final Instant MONDAY = Instant.parse("2026-12-14T00:00:00Z");

	@Autowired
	MockMvc mockMvc;

	@Autowired
	TestClock clock;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	WalletReconciliation reconciliation;

	TestUsers users;

	String socialToken;

	String access;

	long userId;

	@BeforeEach
	void setUp() throws Exception {
		clock.setInstant(MONDAY);
		users = new TestUsers(mockMvc);
		socialToken = "fake-" + UUID.randomUUID();
		access = users.consented(socialToken);
		long glucose = post("/glucose-records", glucoseJson("OTHER", MONDAY.minusSeconds(600)));
		userId = jdbc.queryForObject("select user_id from glucose_records where id = ?", Long.class, glucose);
		awaitLedger("WELCOME");
	}

	@Nested
	@DisplayName("시작 선물")
	class Welcome {

		@Test
		@DisplayName("온보딩을 마치면 시작 선물 +10을 한 번 받는다")
		void once() {
			assertThat(jdbc.queryForMap(
					"select amount, reason from reward_ledger where user_id = ? and idempotency_key = 'WELCOME'", userId))
				.containsEntry("amount", 10)
				.containsEntry("reason", "WELCOME");
		}

		@Test
		@DisplayName("동의를 다시 저장하거나 온보딩 완료를 다시 보내도 시작 선물을 또 받지 않는다")
		void notAgain() throws Exception {
			mockMvc
				.perform(MockMvcRequestBuilders.post("/users/me/consents")
					.header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"consents\": [{\"type\": \"MARKETING\", \"version\": \"2026-12-01\", \"agreed\": true}]}"))
				.andExpect(status().isOk());
			mockMvc.perform(MockMvcRequestBuilders.post("/users/me/onboarding")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + access)).andExpect(status().isOk());
			long fasting = post("/glucose-records", glucoseJson("FASTING", MONDAY.minusSeconds(300)));
			awaitLedger("FASTING:" + fasting);

			assertThat(count("reason = 'WELCOME'")).isEqualTo(1);
		}

	}

	@Nested
	@DisplayName("GET /wallet")
	class Wallet {

		@Test
		@DisplayName("잔액, 오늘 받은 수(상한 안) · 하루 상한, 최근 지급(최근 순)을 준다")
		void wallet() throws Exception {
			long fasting = post("/glucose-records", glucoseJson("FASTING", MONDAY.minusSeconds(300)));
			awaitLedger("FASTING:" + fasting);

			get("/wallet").andExpect(status().isOk())
				.andExpect(jsonPath("$.balance").value(12))
				.andExpect(jsonPath("$.today.earned").value(2))
				.andExpect(jsonPath("$.today.dailyCap").value(15))
				.andExpect(jsonPath("$.recent[0].amount").value(2))
				.andExpect(jsonPath("$.recent[0].reason").value("FASTING_RECORDED"))
				.andExpect(jsonPath("$.recent[0].sourceType").value("GLUCOSE"))
				.andExpect(jsonPath("$.recent[0].sourceId").value(fasting))
				.andExpect(jsonPath("$.recent[0].createdAt").exists())
				.andExpect(jsonPath("$.recent[1].reason").value("WELCOME"));
		}

		@Test
		@DisplayName("다른 사용자의 지급은 보이지 않는다")
		void onlyMine() throws Exception {
			var other = new TestUsers(mockMvc).consented();

			mockMvc.perform(MockMvcRequestBuilders.get("/wallet").header(HttpHeaders.AUTHORIZATION, "Bearer " + other))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.today.earned").value(0))
				.andExpect(jsonPath("$.recent[*].reason").value(org.hamcrest.Matchers.everyItem(
						org.hamcrest.Matchers.is("WELCOME"))));
		}

	}

	@Nested
	@DisplayName("GET /reward-ledger")
	class Ledger {

		@Test
		@DisplayName("최근 순으로 size만큼 주고, nextCursor로 다음 쪽을 이어 받는다. 마지막 쪽은 nextCursor가 없다")
		void cursor() throws Exception {
			for (int i = 0; i < 4; i++) {
				insertLedger("TEST:" + i, 1);
			}

			var first = get("/reward-ledger?size=3").andExpect(status().isOk())
				.andExpect(jsonPath("$.items", hasSize(3)))
				.andExpect(jsonPath("$.items[0].reason").value("MISSION_DAY"));
			String cursor = JsonPath.read(first.andReturn().getResponse().getContentAsString(), "$.nextCursor");

			get("/reward-ledger?size=3&cursor=" + cursor).andExpect(jsonPath("$.items", hasSize(2)))
				.andExpect(jsonPath("$.items[1].reason").value("WELCOME"))
				.andExpect(jsonPath("$.nextCursor").value(nullValue()));
		}

		@Test
		@DisplayName("size를 보내지 않으면 20개씩")
		void defaultSize() throws Exception {
			for (int i = 0; i < 21; i++) {
				insertLedger("TEST:" + i, 1);
			}

			get("/reward-ledger").andExpect(jsonPath("$.items", hasSize(20))).andExpect(jsonPath("$.nextCursor").exists());
		}

	}

	@Nested
	@DisplayName("이번 주 목표")
	class Weekly {

		@Test
		@DisplayName("한 주에 기록한 날이 3일이 되면 그날 주간 목표 +5 (WEEKLY:2026-W51), 2일(월 · 화)이면 없다")
		void thirdDay() throws Exception {
			long tuesday = recordOn(MONDAY.plus(Duration.ofDays(1)));
			awaitLedger("EXERCISE:" + tuesday);
			assertThat(count("reason = 'WEEKLY_GOAL'")).isZero();

			recordOn(MONDAY.plus(Duration.ofDays(2)));

			assertThat(awaitLedger("WEEKLY:2026-W51")).isEqualTo(5);
		}

		@Test
		@DisplayName("간식 · 공복이 아닌 혈당도 기록한 날로 센다 (보상이 없는 기록도)")
		void anyRecordCounts() throws Exception {
			clock.setInstant(MONDAY.plus(Duration.ofDays(1)));
			access = users.loggedIn(socialToken);
			post("/meal-records", """
					{"clientRequestId": "%s", "mealType": "SNACK", "eatenAt": "%s"}""".formatted(UUID.randomUUID(),
					MONDAY.plus(Duration.ofDays(1)).minusSeconds(60)));
			recordOn(MONDAY.plus(Duration.ofDays(2)));

			assertThat(awaitLedger("WEEKLY:2026-W51")).isEqualTo(5);
		}

		@Test
		@DisplayName("24시간 넘게 지난 시각으로 몰아 적은 기록은 기록한 날로 세지 않는다")
		void backfillNotCounted() throws Exception {
			clock.setInstant(MONDAY.plus(Duration.ofDays(3)));
			access = users.loggedIn(socialToken);
			post("/glucose-records", glucoseJson("OTHER", MONDAY.plus(Duration.ofDays(1))));
			long last = post("/exercise-records", exerciseJson(MONDAY.plus(Duration.ofDays(3)).minusSeconds(60)));
			awaitLedger("EXERCISE:" + last);

			assertThat(count("reason = 'WEEKLY_GOAL'")).isZero();
		}

		/** 그 시각으로 시계를 옮기고 운동을 하나 적는다 (그날 = 기록한 날) */
		long recordOn(Instant at) throws Exception {
			clock.setInstant(at);
			access = users.loggedIn(socialToken);
			return post("/exercise-records", exerciseJson(at.minusSeconds(30)));
		}

	}

	@Test
	@DisplayName("매일 확인: 지갑 잔액이 원장 합과 다르면 원장 기준으로 고친다")
	void reconcile() {
		jdbc.update("update user_wallets set balance = 999 where user_id = ?", userId);

		int fixed = reconciliation.run();

		assertThat(fixed).isGreaterThanOrEqualTo(1);
		assertThat(jdbc.queryForObject("select balance from user_wallets where user_id = ?", Integer.class, userId))
			.isEqualTo(10);
	}

	@Test
	@DisplayName("매일 확인: 원장이 비어 있는 지갑도 잔액을 0으로 고치고, 고친 시각은 서버 시계를 따른다")
	void reconcileEmptyLedger() throws Exception {
		new TestUsers(mockMvc).loggedIn();
		long other = jdbc.queryForObject("select max(id) from users", Long.class);
		jdbc.update("insert into user_wallets (user_id, balance, version, updated_at) values (?, 7, 0, now())", other);

		reconciliation.run();

		assertThat(jdbc.queryForMap("select balance, updated_at from user_wallets where user_id = ?", other))
			.containsEntry("balance", 0)
			.containsEntry("updated_at", Timestamp.from(clock.instant()));
	}

	void insertLedger(String key, int amount) {
		jdbc.update("""
				insert into reward_ledger (user_id, amount, reason, idempotency_key, local_date, created_at)
				values (?, ?, 'MISSION_DAY', ?, ?, ?)""", userId, amount, key, Date.valueOf(LocalDate.of(2026, 12, 14)),
				Timestamp.from(clock.instant()));
	}

	int count(String where) {
		return jdbc.queryForObject("select count(*) from reward_ledger where user_id = ? and " + where, Integer.class,
				userId);
	}

	int awaitLedger(String key) {
		Awaitility.await()
			.atMost(Duration.ofSeconds(5))
			.until(() -> count("idempotency_key = '" + key + "'") == 1);
		return jdbc.queryForObject("select amount from reward_ledger where user_id = ? and idempotency_key = ?",
				Integer.class, userId, key);
	}

	static String glucoseJson(String context, Instant measuredAt) {
		return """
				{"clientRequestId": "%s", "valueMgDl": 120, "measuredAt": "%s", "context": "%s"}"""
			.formatted(UUID.randomUUID(), measuredAt, context);
	}

	static String exerciseJson(Instant startedAt) {
		return """
				{"clientRequestId": "%s", "kind": "WALK", "startedAt": "%s", "durationMin": 20, "intensity": "LIGHT"}"""
			.formatted(UUID.randomUUID(), startedAt);
	}

	ResultActions get(String path) throws Exception {
		return mockMvc.perform(MockMvcRequestBuilders.get(path).header(HttpHeaders.AUTHORIZATION, "Bearer " + access));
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
