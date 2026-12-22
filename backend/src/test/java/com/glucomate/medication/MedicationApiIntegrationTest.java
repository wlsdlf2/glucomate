package com.glucomate.medication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import com.glucomate.support.IntegrationTest;
import com.glucomate.support.TestClock;
import com.glucomate.support.TestUsers;
import com.jayway.jsonpath.JsonPath;

@IntegrationTest
@AutoConfigureMockMvc
class MedicationApiIntegrationTest {

	/** 서울 2026-12-16(수) 12:00 */
	static final Instant NOW = Instant.parse("2026-12-16T03:00:00Z");

	@Autowired
	MockMvc mockMvc;

	@Autowired
	TestClock clock;

	@Autowired
	JdbcTemplate jdbc;

	String access;

	long userId;

	String socialToken;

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

	static String schedule(String slot, String labels, String repeat, String days) {
		return """
				{"slot":"%s","customTime":null,"labels":%s,"repeat":"%s","daysOfWeek":%s}"""
			.formatted(slot, labels, repeat, days);
	}

	static final String MORNING = schedule("AFTER_BREAKFAST", "[\"아침 약\"]", "DAILY", "[]");

	static String check(long scheduleId, String date, String status) {
		return """
				{"scheduleId":%d,"date":"%s","status":"%s","source":"HOME"}""".formatted(scheduleId, date, status);
	}

	@Test
	@DisplayName("건강정보 동의를 철회하면 일정 추가 · 수정과 체크는 403 HEALTH_CONSENT_REVOKED, 조회 · 삭제는 된다")
	void healthConsentRevoked() throws Exception {
		long id = idOf(perform(post("/medication-schedules", MORNING)).andExpect(status().isCreated()));
		perform(post("/users/me/consents",
				"{\"consents\":[{\"type\":\"SENSITIVE_HEALTH\",\"version\":\"2026-12-01\",\"agreed\":false}]}"))
			.andExpect(status().isOk());

		for (var request : java.util.List.of(
				post("/medication-schedules", schedule("BEDTIME", "[]", "DAILY", "[]")),
				patch("/medication-schedules/" + id, MORNING), put("/medication-logs", check(id, "2026-12-16", "TAKEN")))) {
			perform(request).andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("HEALTH_CONSENT_REVOKED"));
		}
		perform(get("/medication-schedules")).andExpect(status().isOk());
		perform(delete("/medication-schedules/" + id)).andExpect(status().isNoContent());
	}

	@Nested
	@DisplayName("일정")
	class Schedules {

		@Test
		@DisplayName("만들면 201, 활성 일정 목록에 시점 · 별칭 · 주기가 보인다")
		void create() throws Exception {
			long id = idOf(perform(post("/medication-schedules", MORNING)).andExpect(status().isCreated()));

			perform(get("/medication-schedules")).andExpect(status().isOk())
				.andExpect(jsonPath("$.items[0].id").value(id))
				.andExpect(jsonPath("$.items[0].slot").value("AFTER_BREAKFAST"))
				.andExpect(jsonPath("$.items[0].slotLabel").value("아침 식후"))
				.andExpect(jsonPath("$.items[0].labels[0]").value("아침 약"))
				.andExpect(jsonPath("$.items[0].repeat").value("DAILY"));
		}

		@Test
		@DisplayName("같은 시점을 같은 내용으로 다시 만들면 200 기존 일정, 다른 내용이면 409 (응답에 약 이름 없음)")
		void sameSlot() throws Exception {
			long id = idOf(perform(post("/medication-schedules", MORNING)).andExpect(status().isCreated()));

			assertThat(idOf(perform(post("/medication-schedules", MORNING)).andExpect(status().isOk()))).isEqualTo(id);
			var body = perform(post("/medication-schedules", schedule("AFTER_BREAKFAST", "[\"혈압약\"]", "DAILY", "[]")))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("MEDICATION_SLOT_DUPLICATED"))
				.andReturn()
				.getResponse()
				.getContentAsString();
			assertThat(body).doesNotContain("혈압약");
		}

		@Test
		@DisplayName("규칙에 어긋나면 400 VALIDATION_FAILED와 항목 (직접 시각 없음 · 주 1회 요일 2개)")
		void invalid() throws Exception {
			perform(post("/medication-schedules", schedule("CUSTOM", "[]", "WEEKLY", "[1,3]")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
				.andExpect(jsonPath("$.errors[*].field").value(org.hamcrest.Matchers.containsInAnyOrder("customTime",
						"daysOfWeek")))
				.andExpect(jsonPath("$.errors[*].code").value(org.hamcrest.Matchers
					.containsInAnyOrder("MEDICATION_TIME_REQUIRED", "MEDICATION_DAYS_ONE_DAY")));
		}

		@Test
		@DisplayName("같은 시점을 동시에 만들어도 일정은 하나, 응답은 201 하나와 200 (500 없음)")
		void concurrentSameSlot() throws Exception {
			var pool = java.util.concurrent.Executors.newFixedThreadPool(4);
			try {
				var futures = new java.util.ArrayList<java.util.concurrent.Future<Integer>>();
				for (int i = 0; i < 4; i++) {
					futures.add(pool.submit(() -> perform(post("/medication-schedules", MORNING)).andReturn()
						.getResponse()
						.getStatus()));
				}
				var statuses = new java.util.ArrayList<Integer>();
				for (var f : futures) {
					statuses.add(f.get());
				}
				assertThat(statuses).containsOnly(201, 200).containsOnlyOnce(201);
			}
			finally {
				pool.shutdown();
			}
			assertThat(jdbc.queryForObject("select count(*) from medication_schedules where user_id = ?", Integer.class,
					userId))
				.isEqualTo(1);
		}

		@Test
		@DisplayName("활성 일정이 8개면 더 만들 수 없다 (409)")
		void limit() throws Exception {
			for (var slot : List.of("WAKE_UP", "BEFORE_BREAKFAST", "AFTER_BREAKFAST", "AFTER_LUNCH", "BEFORE_DINNER",
					"AFTER_DINNER", "BEDTIME")) {
				perform(post("/medication-schedules", schedule(slot, "[]", "DAILY", "[]"))).andExpect(status().isCreated());
			}
			perform(post("/medication-schedules",
					"{\"slot\":\"CUSTOM\",\"customTime\":\"15:00\",\"labels\":[],\"repeat\":\"DAILY\",\"daysOfWeek\":[]}"))
				.andExpect(status().isCreated());

			perform(post("/medication-schedules",
					"{\"slot\":\"CUSTOM\",\"customTime\":\"16:00\",\"labels\":[],\"repeat\":\"DAILY\",\"daysOfWeek\":[]}"))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("MEDICATION_LIMIT_EXCEEDED"));
		}

		@Test
		@DisplayName("고치면 별칭 · 주기가 바뀌고, 지우면 목록에서 빠지지만 체크 기록은 남는다")
		void updateAndDelete() throws Exception {
			long id = idOf(perform(post("/medication-schedules", MORNING)));
			perform(put("/medication-logs", check(id, "2026-12-16", "TAKEN"))).andExpect(status().isOk());

			perform(patch("/medication-schedules/" + id, schedule("AFTER_BREAKFAST", "[]", "DAYS_OF_WEEK", "[1,3,5]")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.repeat").value("DAYS_OF_WEEK"))
				.andExpect(jsonPath("$.daysOfWeek.length()").value(3));
			perform(delete("/medication-schedules/" + id)).andExpect(status().isNoContent());

			perform(get("/medication-schedules")).andExpect(jsonPath("$.items.length()").value(0));
			assertThat(jdbc.queryForObject("select count(*) from medication_logs where schedule_id = ?", Integer.class, id))
				.isEqualTo(1);
		}

		@Test
		@DisplayName("남의 일정은 고치기 · 지우기 · 체크 모두 404")
		void others() throws Exception {
			long id = idOf(perform(post("/medication-schedules", MORNING)));
			access = new TestUsers(mockMvc).consented("fake-" + UUID.randomUUID());

			perform(patch("/medication-schedules/" + id, MORNING)).andExpect(status().isNotFound());
			perform(delete("/medication-schedules/" + id)).andExpect(status().isNotFound());
			perform(put("/medication-logs", check(id, "2026-12-16", "TAKEN"))).andExpect(status().isNotFound());
		}

	}

	@Nested
	@DisplayName("체크")
	class Logs {

		@Test
		@DisplayName("그날 해당하는 일정만 시점 순서로, 체크 안 했으면 상태 null")
		void today() throws Exception {
			perform(post("/medication-schedules", schedule("BEDTIME", "[]", "DAILY", "[]")));
			perform(post("/medication-schedules", MORNING));
			// 수요일(3)이 아닌 주 1회
			perform(post("/medication-schedules", schedule("WAKE_UP", "[]", "WEEKLY", "[7]")));

			perform(get("/medication-logs")).andExpect(status().isOk())
				.andExpect(jsonPath("$.date").value("2026-12-16"))
				.andExpect(jsonPath("$.items.length()").value(2))
				.andExpect(jsonPath("$.items[0].slot").value("AFTER_BREAKFAST"))
				.andExpect(jsonPath("$.items[0].status").doesNotExist())
				.andExpect(jsonPath("$.items[1].slot").value("BEDTIME"));
		}

		@Test
		@DisplayName("체크하면 상태 · 시각이 남고, 다시 체크하면 바뀐다. 별사탕 +1은 처음 한 번만")
		void checkAndChange() throws Exception {
			long id = idOf(perform(post("/medication-schedules", MORNING)));

			perform(put("/medication-logs", check(id, "2026-12-16", "TAKEN"))).andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("TAKEN"))
				.andExpect(jsonPath("$.checkedAt").value("2026-12-16T03:00:00Z"));
			perform(put("/medication-logs", check(id, "2026-12-16", "MISSED"))).andExpect(status().isOk());

			perform(get("/medication-logs?date=2026-12-16")).andExpect(jsonPath("$.items[0].status").value("MISSED"));
			assertThat(awaitLedger("MEDICATION:" + id + ":2026-12-16")).isEqualTo(1);
			Thread.sleep(300);
			assertThat(jdbc.queryForObject("select count(*) from reward_ledger where user_id = ? and reason = 'MEDICATION_CHECKED'",
					Integer.class, userId))
				.isEqualTo(1);
		}

		@Test
		@DisplayName("오늘 해당하는 시점이 둘이면 둘 다 별사탕을 받는다 (하루 복약 몫 = 해당 일정 수)")
		void rewardPerDueSchedule() throws Exception {
			long morning = idOf(perform(post("/medication-schedules", MORNING)));
			long night = idOf(perform(post("/medication-schedules", schedule("BEDTIME", "[]", "DAILY", "[]"))));

			perform(put("/medication-logs", check(morning, "2026-12-16", "TAKEN")));
			perform(put("/medication-logs", check(night, "2026-12-16", "MISSED")));

			assertThat(awaitLedger("MEDICATION:" + morning + ":2026-12-16")).isEqualTo(1);
			assertThat(awaitLedger("MEDICATION:" + night + ":2026-12-16")).isEqualTo(1);
		}

		@Test
		@DisplayName("오늘이 아닌 날은 400 MEDICATION_DATE_NOT_EDITABLE, 그날 해당하지 않는 일정은 400 MEDICATION_NOT_DUE")
		void notEditable() throws Exception {
			long id = idOf(perform(post("/medication-schedules", MORNING)));
			long sunday = idOf(perform(post("/medication-schedules", schedule("WAKE_UP", "[]", "WEEKLY", "[7]"))));

			perform(put("/medication-logs", check(id, "2026-12-15", "TAKEN"))).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("MEDICATION_DATE_NOT_EDITABLE"));
			perform(put("/medication-logs", check(sunday, "2026-12-16", "TAKEN"))).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("MEDICATION_NOT_DUE"));
		}

		@Test
		@DisplayName("지난 날짜는 그날 있던 일정 기준: 그 뒤에 지운 일정은 보이고, 그 뒤에 만든 일정은 안 보인다")
		void pastDay() throws Exception {
			long deleted = idOf(perform(post("/medication-schedules", MORNING)));
			perform(put("/medication-logs", check(deleted, "2026-12-16", "TAKEN")));

			moveClock(Instant.parse("2026-12-17T03:00:00Z"));
			perform(delete("/medication-schedules/" + deleted));
			perform(post("/medication-schedules", schedule("BEDTIME", "[]", "DAILY", "[]")));

			perform(get("/medication-logs?date=2026-12-16")).andExpect(jsonPath("$.items.length()").value(1))
				.andExpect(jsonPath("$.items[0].scheduleId").value(deleted))
				.andExpect(jsonPath("$.items[0].status").value("TAKEN"));
			perform(get("/medication-logs")).andExpect(jsonPath("$.items.length()").value(1))
				.andExpect(jsonPath("$.items[0].slot").value("BEDTIME"));
		}

		@Test
		@DisplayName("지운 일정은 체크할 수 없다 (404)")
		void deleted() throws Exception {
			long id = idOf(perform(post("/medication-schedules", MORNING)));
			perform(delete("/medication-schedules/" + id));

			perform(put("/medication-logs", check(id, "2026-12-16", "TAKEN"))).andExpect(status().isNotFound());
		}

	}

	int awaitLedger(String key) {
		Awaitility.await()
			.atMost(Duration.ofSeconds(5))
			.until(() -> jdbc.queryForObject(
					"select count(*) from reward_ledger where user_id = ? and idempotency_key = ?", Integer.class,
					userId, key) == 1);
		return jdbc.queryForObject("select amount from reward_ledger where user_id = ? and idempotency_key = ?",
				Integer.class, userId, key);
	}

	ResultActions perform(MockHttpServletRequestBuilder request) throws Exception {
		return mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + access));
	}

	static MockHttpServletRequestBuilder get(String path) {
		return MockMvcRequestBuilders.get(path);
	}

	static MockHttpServletRequestBuilder delete(String path) {
		return MockMvcRequestBuilders.delete(path);
	}

	static MockHttpServletRequestBuilder post(String path, String json) {
		return MockMvcRequestBuilders.post(path).contentType(MediaType.APPLICATION_JSON).content(json);
	}

	static MockHttpServletRequestBuilder put(String path, String json) {
		return MockMvcRequestBuilders.put(path).contentType(MediaType.APPLICATION_JSON).content(json);
	}

	static MockHttpServletRequestBuilder patch(String path, String json) {
		return MockMvcRequestBuilders.patch(path).contentType(MediaType.APPLICATION_JSON).content(json);
	}

	static long idOf(ResultActions result) throws Exception {
		return ((Number) JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
	}

	long userIdOf(String token) throws Exception {
		var body = mockMvc.perform(get("/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
			.andReturn()
			.getResponse()
			.getContentAsString();
		return ((Number) JsonPath.read(body, "$.id")).longValue();
	}

}
