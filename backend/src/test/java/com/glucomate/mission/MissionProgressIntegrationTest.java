package com.glucomate.mission;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.awaitility.Awaitility;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import com.glucomate.mission.application.MissionProgressService;
import com.glucomate.support.IntegrationTest;
import com.glucomate.support.TestClock;
import com.glucomate.support.TestUsers;
import com.jayway.jsonpath.JsonPath;

@IntegrationTest
@AutoConfigureMockMvc
@DisplayName("실험 진행 (기록 이벤트 → 수행한 날 → 별사탕)")
class MissionProgressIntegrationTest {

	/** 실험 시작: 서울 2026-12-16(수) 09:00 */
	static final Instant STARTS = Instant.parse("2026-12-16T00:00:00Z");

	/** 테스트의 지금: 서울 2026-12-16(수) 22:00 */
	static final Instant NOW = Instant.parse("2026-12-16T13:00:00Z");

	static final LocalDate TODAY = LocalDate.of(2026, 12, 16);

	@Autowired
	MockMvc mockMvc;

	@Autowired
	TestClock clock;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	MissionProgressService progress;

	String access;

	String socialToken;

	long userId;

	@BeforeEach
	void setUp() throws Exception {
		clock.setInstant(NOW);
		socialToken = "fake-" + UUID.randomUUID();
		access = new TestUsers(mockMvc).consented(socialToken);
		userId = userIdOf(access);
	}

	/** 시계를 옮기고 새 Access 토큰을 받는다 (30분이 지나면 만료) */
	void moveClock(Instant instant) throws Exception {
		clock.setInstant(instant);
		access = new TestUsers(mockMvc).loggedIn(socialToken);
	}

	@Nested
	@DisplayName("식사를 실험에 넣기 (M-01 저녁 탄수)")
	class LinkedMeal {

		long missionId;

		@BeforeEach
		void startMission() {
			missionId = insertInProgress(userId, "M-01", "DINNER", null, "HIGH", 3);
		}

		@Test
		@DisplayName("실험에 넣은 저녁(탄수 보통)을 적으면 그날이 수행한 날이 되고 별사탕 +3을 받는다")
		void performedDayAndReward() throws Exception {
			long meal = post("/meal-records", linkedDinner("2026-12-16T10:00:00Z", "MEDIUM", missionId));

			awaitAttempts(missionId, 1);
			assertThat(jdbc.queryForMap("select * from mission_attempts where user_mission_id = ?", missionId))
				.containsEntry("local_date", java.sql.Date.valueOf(TODAY))
				.containsEntry("record_type", "MEAL")
				.containsEntry("record_id", meal);
			assertThat(successCount(missionId)).isEqualTo(1);
			assertThat(awaitLedgerAmount("MISSION_DAY:" + missionId + ":2026-12-16")).isEqualTo(3);
		}

		@Test
		@DisplayName("탄수가 평소와 같거나 실험에 넣지 않은 저녁은 수행이 아니다")
		void notPerformed() throws Exception {
			post("/meal-records", linkedDinner("2026-12-16T10:00:00Z", "HIGH", missionId));
			post("/meal-records", linkedDinner("2026-12-16T10:30:00Z", "LOW", null));
			// 진행 계산이 끝난 것을 알기 위해 수행이 되는 기록을 마지막에 하나 넣는다
			moveClock(NOW.plus(Duration.ofDays(1)));
			post("/meal-records", linkedDinner("2026-12-17T10:00:00Z", "LOW", missionId));

			awaitAttempts(missionId, 1);
			assertThat(attemptDates(missionId)).containsExactly(TODAY.plusDays(1));
		}

		@Test
		@DisplayName("기록을 지우면 수행한 날에서 빠지지만 받은 별사탕은 그대로")
		void deleteRemovesDay() throws Exception {
			long meal = post("/meal-records", linkedDinner("2026-12-16T10:00:00Z", "MEDIUM", missionId));
			awaitLedgerAmount("MISSION_DAY:" + missionId + ":2026-12-16");

			perform(MockMvcRequestBuilders.delete("/meal-records/" + meal), status().isNoContent());

			awaitAttempts(missionId, 0);
			assertThat(successCount(missionId)).isZero();
			assertThat(ledgerCount("MISSION_DAY:" + missionId + ":2026-12-16")).isEqualTo(1);
		}

		@Test
		@DisplayName("다른 사용자의 실험 id를 넣은 식사는 무시한다")
		void othersMissionIgnored() throws Exception {
			var otherAccess = new TestUsers(mockMvc).consented();
			long otherMission = insertInProgress(userIdOf(otherAccess), "M-01", "DINNER", null, "HIGH", 3);

			post("/meal-records", linkedDinner("2026-12-16T10:00:00Z", "LOW", otherMission));
			post("/meal-records", linkedDinner("2026-12-16T10:30:00Z", "LOW", missionId));

			awaitAttempts(missionId, 1);
			assertThat(attemptCount(otherMission)).isZero();
		}

		@Test
		@DisplayName("서로 다른 3일에 수행하면 목표 횟수에 닿아 끝남(COMPLETED)")
		void completed() throws Exception {
			for (int d = 0; d < 3; d++) {
				moveClock(NOW.plus(Duration.ofDays(d)));
				post("/meal-records", linkedDinner(STARTS.plus(Duration.ofDays(d)).plus(Duration.ofHours(10)).toString(),
						"LOW", missionId));
				awaitAttempts(missionId, d + 1);
			}

			Awaitility.await().atMost(Duration.ofSeconds(5)).until(() -> "COMPLETED".equals(statusOf(missionId)));
			assertThat(successCount(missionId)).isEqualTo(3);
		}

	}

	@Nested
	@DisplayName("기록 습관 실험")
	class Habit {

		@Test
		@DisplayName("M-06: 공복 혈당을 적으면 수행한 날, 공복이 아닌 혈당은 아님")
		void fasting() throws Exception {
			long missionId = insertInProgress(userId, "M-06", null, null, null, 3);

			post("/glucose-records", glucose("OTHER", "2026-12-16T01:00:00Z"));
			long fasting = post("/glucose-records", glucose("FASTING", "2026-12-16T00:30:00Z"));

			awaitAttempts(missionId, 1);
			assertThat(jdbc.queryForMap("select * from mission_attempts where user_mission_id = ?", missionId))
				.containsEntry("local_date", java.sql.Date.valueOf(TODAY))
				.containsEntry("record_type", "GLUCOSE")
				.containsEntry("record_id", fasting);
		}

		@Test
		@DisplayName("M-02: 저녁 뒤 60분 안에 시작한 운동을 적으면 수행한 날")
		void walk() throws Exception {
			long missionId = insertInProgress(userId, "M-02", "DINNER", null, null, 3);
			post("/meal-records", linkedDinner("2026-12-16T10:00:00Z", null, null));

			post("/exercise-records", """
					{"clientRequestId": "%s", "kind": "WALK", "startedAt": "2026-12-16T10:40:00Z", "durationMin": 15,
					 "intensity": "LIGHT"}""".formatted(UUID.randomUUID()));

			awaitAttempts(missionId, 1);
		}

	}

	@Nested
	@DisplayName("기간 끝")
	class PeriodEnd {

		// 시작일 12-16이 1일째 → 7일째 마지막 12-22 23:59(서울), 8일째 시작 12-23 00:00(서울)
		@ParameterizedTest(name = "{0} → {1}")
		@CsvSource({ "2026-12-22T14:59:00Z, IN_PROGRESS", "2026-12-22T15:00:00Z, FAILED" })
		@DisplayName("8일째가 되면 기간 끝 처리(매시 작업)가 목표를 못 채운 실험을 FAILED로, 7일째까지는 그대로")
		void failedAfterPeriod(Instant at, String expected) {
			long missionId = insertInProgress(userId, "M-06", null, null, null, 3);

			clock.setInstant(at);
			progress.closeEnded();

			assertThat(statusOf(missionId)).isEqualTo(expected);
		}

		@Test
		@DisplayName("끝난 실험은 기록을 지워도 상태를 되돌리지 않는다")
		void endedStaysEnded() throws Exception {
			long missionId = insertInProgress(userId, "M-06", null, null, null, 1);
			long fasting = post("/glucose-records", glucose("FASTING", "2026-12-16T01:00:00Z"));
			Awaitility.await().atMost(Duration.ofSeconds(5)).until(() -> "COMPLETED".equals(statusOf(missionId)));

			perform(MockMvcRequestBuilders.delete("/glucose-records/" + fasting), status().isNoContent());
			post("/glucose-records", glucose("OTHER", "2026-12-16T02:00:00Z"));

			Thread.sleep(500);
			assertThat(statusOf(missionId)).isEqualTo("COMPLETED");
		}

	}

	@Nested
	@DisplayName("식사 기록의 missionId")
	class MealMissionId {

		@Test
		@DisplayName("식사에 넣은 실험 id를 저장하고, 같은 clientRequestId에 다른 실험 id면 409")
		void storedAndIdempotent() throws Exception {
			var requestId = UUID.randomUUID();
			var body = """
					{"clientRequestId": "%s", "mealType": "DINNER", "eatenAt": "2026-12-16T00:00:00Z", "missionId": %s}""";

			long meal = post("/meal-records", body.formatted(requestId, 77));

			assertThat(jdbc.queryForObject("select mission_id from meal_records where id = ?", Long.class, meal))
				.isEqualTo(77L);
			perform(mealRequest(body.formatted(requestId, 78)), status().isConflict());
			perform(mealRequest(body.formatted(requestId, 77)), status().isOk());
		}

	}

	// --- 도우미

	long insertInProgress(long owner, String template, String mealType, String key, String usualCarbs,
			int targetCount) {
		return jdbc.queryForObject("""
				insert into user_missions (user_id, template_code, title, reason, target_meal_type, target_key, status,
				  usual_carbs_level, target_count, success_count, suggested_on, start_date, starts_at, ends_at,
				  created_at, updated_at)
				values (?, ?, '실험', '이유', ?, ?, 'IN_PROGRESS', ?, ?, 0, ?, ?, ?, ?, ?, ?)
				returning id""", Long.class, owner, template, mealType, key, usualCarbs, targetCount,
				java.sql.Date.valueOf(TODAY), java.sql.Date.valueOf(TODAY), Timestamp.from(STARTS),
				Timestamp.from(Instant.parse("2026-12-22T15:00:00Z")), Timestamp.from(NOW), Timestamp.from(NOW));
	}

	void awaitAttempts(long missionId, int count) {
		Awaitility.await().atMost(Duration.ofSeconds(5)).until(() -> attemptCount(missionId) == count);
	}

	int attemptCount(long missionId) {
		return jdbc.queryForObject("select count(*) from mission_attempts where user_mission_id = ?", Integer.class,
				missionId);
	}

	List<LocalDate> attemptDates(long missionId) {
		return jdbc.queryForList("select local_date from mission_attempts where user_mission_id = ? order by local_date",
				java.sql.Date.class, missionId)
			.stream()
			.map(java.sql.Date::toLocalDate)
			.toList();
	}

	int successCount(long missionId) {
		return jdbc.queryForObject("select success_count from user_missions where id = ?", Integer.class, missionId);
	}

	String statusOf(long missionId) {
		return jdbc.queryForObject("select status from user_missions where id = ?", String.class, missionId);
	}

	int awaitLedgerAmount(String key) {
		Awaitility.await().atMost(Duration.ofSeconds(5)).until(() -> ledgerCount(key) == 1);
		return jdbc.queryForObject("select amount from reward_ledger where user_id = ? and idempotency_key = ?",
				Integer.class, userId, key);
	}

	int ledgerCount(String key) {
		return jdbc.queryForObject("select count(*) from reward_ledger where user_id = ? and idempotency_key = ?",
				Integer.class, userId, key);
	}

	long userIdOf(String token) throws Exception {
		var body = mockMvc.perform(MockMvcRequestBuilders.get("/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
			.andExpect(status().isOk())
			.andReturn()
			.getResponse()
			.getContentAsString();
		return ((Number) JsonPath.read(body, "$.id")).longValue();
	}

	static String linkedDinner(String eatenAt, String carbsLevel, Long missionId) {
		return """
				{"clientRequestId": "%s", "mealType": "DINNER", "eatenAt": "%s", "carbsLevel": %s, "missionId": %s}"""
			.formatted(UUID.randomUUID(), eatenAt, carbsLevel == null ? "null" : "\"" + carbsLevel + "\"",
					missionId == null ? "null" : missionId);
	}

	static String glucose(String context, String measuredAt) {
		return """
				{"clientRequestId": "%s", "valueMgDl": 120, "measuredAt": "%s", "context": "%s"}"""
			.formatted(UUID.randomUUID(), measuredAt, context);
	}

	static MockHttpServletRequestBuilder mealRequest(String json) {
		return MockMvcRequestBuilders.post("/meal-records").contentType(MediaType.APPLICATION_JSON).content(json);
	}

	long post(String path, String json) throws Exception {
		var body = perform(MockMvcRequestBuilders.post(path).contentType(MediaType.APPLICATION_JSON).content(json),
				status().isCreated())
			.getResponse()
			.getContentAsString();
		return ((Number) JsonPath.read(body, "$.id")).longValue();
	}

	MvcResult perform(MockHttpServletRequestBuilder request, ResultMatcher expected) throws Exception {
		return mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + access))
			.andExpect(expected)
			.andReturn();
	}

}
