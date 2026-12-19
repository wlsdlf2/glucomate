package com.glucomate.mission;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import com.glucomate.insight.domain.InsightGroup;
import com.glucomate.insight.domain.InsightResult;
import com.glucomate.insight.domain.InsightType;
import com.glucomate.insight.store.InsightStore;
import com.glucomate.support.IntegrationTest;
import com.glucomate.support.TestClock;
import com.glucomate.support.TestUsers;
import com.jayway.jsonpath.JsonPath;

@IntegrationTest
@AutoConfigureMockMvc
@DisplayName("실험 API")
class MissionApiIntegrationTest {

	/** 서울 2026-12-16(수) 22:00 */
	static final Instant NOW = Instant.parse("2026-12-16T13:00:00Z");

	@Autowired
	MockMvc mockMvc;

	@Autowired
	TestClock clock;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	InsightStore insights;

	String access;

	String socialToken;

	long userId;

	@BeforeEach
	void setUp() throws Exception {
		clock.setInstant(NOW);
		socialToken = "fake-" + UUID.randomUUID();
		access = new TestUsers(mockMvc).consented(socialToken);
		userId = ((Number) JsonPath.read(body(get("/users/me")), "$.id")).longValue();
	}

	@Nested
	@DisplayName("제안")
	class Suggestions {

		@Test
		@DisplayName("인사이트가 없으면 기록 습관 실험(공복 재기 · 식후 2시간 재기)을 제안하고, 다시 불러도 같은 제안")
		void habitsWithoutInsight() throws Exception {
			var first = perform(get("/missions?status=SUGGESTED")).andExpect(status().isOk())
				.andExpect(jsonPath("$.items", hasSize(2)))
				.andExpect(jsonPath("$.items[*].templateCode", contains("M-06", "M-04")))
				.andExpect(jsonPath("$.items[0].title").value("일어나서 공복 혈당을 재 보면 어떨까?"))
				.andExpect(jsonPath("$.items[0].reason").value("기록이 쌓이면 내 기록에 맞춘 실험을 골라 드려요"))
				.andExpect(jsonPath("$.items[0].status").value("SUGGESTED"))
				.andExpect(jsonPath("$.items[0].targetCount").value(3))
				.andExpect(jsonPath("$.items[0].comparison").value("HABIT"))
				.andExpect(jsonPath("$.items[0].linksMeal").value(false))
				.andExpect(jsonPath("$.items[0].baseline").value(nullValue()))
				.andReturn();

			var again = perform(get("/missions?status=SUGGESTED")).andExpect(status().isOk()).andReturn();
			assertThat(ids(again)).isEqualTo(ids(first));
		}

		@Test
		@DisplayName("끼니별 반응 인사이트가 있으면 가장 많이 오른 끼니의 탄수 줄이기를 먼저, 기준선(시작 전 30일 저녁 짝)과 함께")
		void fromInsight() throws Exception {
			dinnerPair("2026-12-14T10:00:00Z", 100, 160);
			dinnerPair("2026-12-15T10:00:00Z", 100, 164);
			insertMealTypeInsight();

			perform(get("/missions?status=SUGGESTED")).andExpect(status().isOk())
				.andExpect(jsonPath("$.items", hasSize(3)))
				.andExpect(jsonPath("$.items[0].templateCode").value("M-01"))
				.andExpect(jsonPath("$.items[0].targetMealType").value("DINNER"))
				.andExpect(jsonPath("$.items[0].title").value("저녁 탄수화물을 한 단계 줄이면 내 혈당은 어떨까?"))
				.andExpect(jsonPath("$.items[0].reason").value("지난 기록에서는 저녁 뒤 혈당이 가장 많이 올랐어요"))
				.andExpect(jsonPath("$.items[0].linksMeal").value(true))
				.andExpect(jsonPath("$.items[0].comparison").value("RISE"))
				.andExpect(jsonPath("$.items[0].periodDays").value(7))
				.andExpect(jsonPath("$.items[0].baseline.averageMgDl").value(62))
				.andExpect(jsonPath("$.items[0].baseline.sampleSize").value(2));
		}

		@Test
		@DisplayName("거절한 제안은 DISMISSED, 오늘은 다시 제안하지 않는다")
		void dismiss() throws Exception {
			long id = suggestionIds().getFirst();

			perform(post("/missions/" + id + "/dismiss")).andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("DISMISSED"));

			assertThat(suggestionIds()).doesNotContain(id).hasSize(1);
		}

		@Test
		@DisplayName("지난날의 제안은 EXPIRED가 되고 새 날의 제안이 생긴다. 지난 제안을 수락하면 409 MISSION_INVALID_STATE")
		void expiredNextDay() throws Exception {
			var yesterday = suggestionIds();

			moveClock(NOW.plus(Duration.ofDays(1)));

			assertThat(suggestionIds()).hasSize(2).doesNotContainAnyElementsOf(yesterday);
			assertThat(statusOf(yesterday.getFirst())).isEqualTo("EXPIRED");
			perform(post("/missions/" + yesterday.getFirst() + "/accept")).andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("MISSION_INVALID_STATE"));
		}

	}

	@Nested
	@DisplayName("수락 · 진행")
	class Accept {

		@Test
		@DisplayName("수락하면 바로 진행 중, 오늘이 1일째 · 7일째가 마지막 날")
		void accept() throws Exception {
			long id = suggestionIds().getFirst();

			perform(post("/missions/" + id + "/accept")).andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("IN_PROGRESS"))
				.andExpect(jsonPath("$.startDate").value("2026-12-16"))
				.andExpect(jsonPath("$.endDate").value("2026-12-22"))
				.andExpect(jsonPath("$.dayNumber").value(1))
				.andExpect(jsonPath("$.successCount").value(0));
		}

		@Test
		@DisplayName("진행 중이 2개면 세 번째 수락은 409 MISSION_LIMIT_EXCEEDED")
		void limit() throws Exception {
			insertMealTypeInsight();
			var ids = suggestionIds();
			assertThat(ids).hasSize(3);

			perform(post("/missions/" + ids.get(0) + "/accept")).andExpect(status().isOk());
			perform(post("/missions/" + ids.get(1) + "/accept")).andExpect(status().isOk());
			perform(post("/missions/" + ids.get(2) + "/accept")).andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("MISSION_LIMIT_EXCEEDED"));
		}

		@Test
		@DisplayName("진행 중인 실험도 그만둘 수 있고(DISMISSED), 끝난 실험을 수락하면 409")
		void stopAndInvalid() throws Exception {
			long id = suggestionIds().getFirst();
			perform(post("/missions/" + id + "/accept")).andExpect(status().isOk());

			perform(post("/missions/" + id + "/dismiss")).andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("DISMISSED"));
			perform(post("/missions/" + id + "/accept")).andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("MISSION_INVALID_STATE"));
		}

		@Test
		@DisplayName("상세는 기간의 날짜별 수행과 오늘이 몇 일째인지 보여 준다")
		void detail() throws Exception {
			long id = acceptFasting();
			moveClock(NOW.plus(Duration.ofMinutes(10)));
			post("/glucose-records", """
					{"clientRequestId": "%s", "valueMgDl": 110, "measuredAt": "2026-12-16T13:05:00Z", "context": "FASTING"}"""
				.formatted(UUID.randomUUID()), 201);
			awaitSuccess(id, 1);

			perform(get("/missions/" + id)).andExpect(status().isOk())
				.andExpect(jsonPath("$.mission.successCount").value(1))
				.andExpect(jsonPath("$.days", hasSize(7)))
				.andExpect(jsonPath("$.days[0].date").value("2026-12-16"))
				.andExpect(jsonPath("$.days[0].performed").value(true))
				.andExpect(jsonPath("$.days[1].performed").value(false))
				.andExpect(jsonPath("$.meals", hasSize(0)));
		}

		@Test
		@DisplayName("식사 실험의 상세는 수행한 식사(날짜 · 메뉴 · 상승폭)를 보여 준다")
		void detailMeals() throws Exception {
			insertMealTypeInsight();
			long id = suggestionIds().getFirst();
			perform(post("/missions/" + id + "/accept")).andExpect(status().isOk());
			moveClock(Instant.parse("2026-12-17T13:00:00Z"));
			post("/glucose-records", glucose(100, "2026-12-17T09:50:00Z", "BEFORE_MEAL"), 201);
			post("/meal-records", """
					{"clientRequestId": "%s", "mealType": "DINNER", "eatenAt": "2026-12-17T10:00:00Z",
					 "menuText": "된장찌개, 밥 반 공기", "carbsLevel": "LOW", "missionId": %d}"""
				.formatted(UUID.randomUUID(), id), 201);
			post("/glucose-records", glucose(144, "2026-12-17T12:00:00Z", "AFTER_MEAL"), 201);
			awaitSuccess(id, 1);

			Awaitility.await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> perform(get("/missions/" + id))
				.andExpect(jsonPath("$.meals", hasSize(1)))
				.andExpect(jsonPath("$.meals[0].date").value("2026-12-17"))
				.andExpect(jsonPath("$.meals[0].menuText").value("된장찌개, 밥 반 공기"))
				.andExpect(jsonPath("$.meals[0].riseMgDl").value(44)));
		}

	}

	@Nested
	@DisplayName("결과 · 한 주 더")
	class Result {

		@Test
		@DisplayName("진행 중인 실험의 결과는 409 MISSION_INVALID_STATE")
		void notEnded() throws Exception {
			long id = acceptFasting();

			perform(get("/missions/" + id + "/result")).andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("MISSION_INVALID_STATE"));
		}

		@Test
		@DisplayName("끝난 기록 습관 실험의 결과는 HABIT, 처음 볼 때만 결과 확인 별사탕 +10")
		void habitResultAndReward() throws Exception {
			long id = acceptFasting();
			for (int d = 0; d < 3; d++) {
				moveClock(NOW.plus(Duration.ofDays(d)).plusSeconds(120));
				post("/glucose-records", glucose(110, NOW.plus(Duration.ofDays(d)).plusSeconds(60).toString(),
						"FASTING"), 201);
				awaitSuccess(id, d + 1);
			}
			Awaitility.await().atMost(Duration.ofSeconds(5)).until(() -> "COMPLETED".equals(statusOf(id)));

			perform(get("/missions/" + id + "/result")).andExpect(status().isOk())
				.andExpect(jsonPath("$.missionId").value(id))
				.andExpect(jsonPath("$.status").value("COMPLETED"))
				.andExpect(jsonPath("$.verdict").value("HABIT"))
				.andExpect(jsonPath("$.performedDays").value(3))
				.andExpect(jsonPath("$.baseline").value(nullValue()))
				.andExpect(jsonPath("$.message").value("일어나서 공복 혈당을 3번 쟀어요"));
			perform(get("/missions/" + id + "/result")).andExpect(status().isOk());

			Awaitility.await().atMost(Duration.ofSeconds(5)).until(() -> ledgerCount("MISSION_RESULT:" + id) == 1);
			Thread.sleep(300);
			assertThat(ledgerCount("MISSION_RESULT:" + id)).isEqualTo(1);
		}

		@Test
		@DisplayName("한 주 더 해보기: 끝난 실험을 같은 내용으로 오늘부터 다시 시작, 진행 중이 2개면 409")
		void retry() throws Exception {
			long id = acceptFasting();
			jdbc.update("update user_missions set status = 'FAILED' where id = ?", id);

			var retried = perform(post("/missions/" + id + "/retry")).andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("IN_PROGRESS"))
				.andExpect(jsonPath("$.templateCode").value("M-06"))
				.andExpect(jsonPath("$.title").value("일어나서 공복 혈당을 재 보면 어떨까?"))
				.andReturn();
			assertThat(((Number) JsonPath.read(retried.getResponse().getContentAsString(), "$.id")).longValue())
				.isNotEqualTo(id);

			long other = suggestionIds().getFirst();
			perform(post("/missions/" + other + "/accept")).andExpect(status().isOk());
			perform(post("/missions/" + id + "/retry")).andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("MISSION_LIMIT_EXCEEDED"));
		}

	}

	@Nested
	@DisplayName("목록 · 남의 실험")
	class ListAndOwnership {

		@Test
		@DisplayName("상태를 주지 않으면 오늘 제안 · 진행 중 · 끝난 실험을 함께 준다")
		void listAll() throws Exception {
			long id = acceptFasting();
			jdbc.update("update user_missions set status = 'COMPLETED' where id = ?", id);
			long running = suggestionIds().getFirst();
			perform(post("/missions/" + running + "/accept")).andExpect(status().isOk());

			var result = perform(get("/missions")).andExpect(status().isOk()).andReturn();

			List<String> statuses = JsonPath.read(result.getResponse().getContentAsString(), "$.items[*].status");
			assertThat(statuses).contains("IN_PROGRESS", "COMPLETED");
		}

		@Test
		@DisplayName("다른 사용자의 실험은 상세 · 수락 · 거절 · 결과 · 한 주 더 모두 404")
		void othersAre404() throws Exception {
			long mine = suggestionIds().getFirst();
			access = new TestUsers(mockMvc).consented();

			perform(get("/missions/" + mine)).andExpect(status().isNotFound());
			perform(post("/missions/" + mine + "/accept")).andExpect(status().isNotFound());
			perform(post("/missions/" + mine + "/dismiss")).andExpect(status().isNotFound());
			perform(get("/missions/" + mine + "/result")).andExpect(status().isNotFound());
			perform(post("/missions/" + mine + "/retry")).andExpect(status().isNotFound());
		}

	}

	// --- 도우미

	/** 공복 재기(M-06) 제안을 수락한다 */
	long acceptFasting() throws Exception {
		var result = perform(get("/missions?status=SUGGESTED")).andReturn();
		List<String> codes = JsonPath.read(result.getResponse().getContentAsString(), "$.items[*].templateCode");
		List<Number> ids = JsonPath.read(result.getResponse().getContentAsString(), "$.items[*].id");
		long id = ids.get(codes.indexOf("M-06")).longValue();
		perform(post("/missions/" + id + "/accept")).andExpect(status().isOk());
		return id;
	}

	void insertMealTypeInsight() {
		insights.insert(userId,
				new InsightResult(InsightType.I02, "MEAL_TYPE", "지난 기록에서는 저녁 뒤 혈당이 가장 많이 올랐어요", 15,
						LocalDate.of(2026, 11, 17), LocalDate.of(2026, 12, 16),
						List.of(new InsightGroup("BREAKFAST", "아침", 40, 5), new InsightGroup("LUNCH", "점심", 50, 5),
								new InsightGroup("DINNER", "저녁", 62, 5))),
				NOW, NOW);
	}

	void dinnerPair(String eatenAt, int before, int after) throws Exception {
		var eaten = Instant.parse(eatenAt);
		post("/glucose-records", glucose(before, eaten.minus(Duration.ofMinutes(10)).toString(), "BEFORE_MEAL"), 201);
		post("/meal-records", """
				{"clientRequestId": "%s", "mealType": "DINNER", "eatenAt": "%s"}""".formatted(UUID.randomUUID(), eatenAt),
				201);
		post("/glucose-records", glucose(after, eaten.plus(Duration.ofMinutes(120)).toString(), "AFTER_MEAL"), 201);
	}

	List<Long> suggestionIds() throws Exception {
		var result = perform(get("/missions?status=SUGGESTED")).andExpect(status().isOk()).andReturn();
		return ids(result);
	}

	static List<Long> ids(MvcResult result) throws Exception {
		List<Number> ids = JsonPath.read(result.getResponse().getContentAsString(), "$.items[*].id");
		return ids.stream().map(Number::longValue).toList();
	}

	String statusOf(long id) {
		return jdbc.queryForObject("select status from user_missions where id = ?", String.class, id);
	}

	void awaitSuccess(long id, int count) {
		Awaitility.await()
			.atMost(Duration.ofSeconds(5))
			.until(() -> jdbc.queryForObject("select success_count from user_missions where id = ?", Integer.class,
					id) == count);
	}

	int ledgerCount(String key) {
		return jdbc.queryForObject("select count(*) from reward_ledger where user_id = ? and idempotency_key = ?",
				Integer.class, userId, key);
	}

	void moveClock(Instant instant) throws Exception {
		clock.setInstant(instant);
		access = new TestUsers(mockMvc).loggedIn(socialToken);
	}

	static String glucose(int value, String measuredAt, String context) {
		return """
				{"clientRequestId": "%s", "valueMgDl": %d, "measuredAt": "%s", "context": "%s"}"""
			.formatted(UUID.randomUUID(), value, measuredAt, context);
	}

	static MockHttpServletRequestBuilder get(String path) {
		return MockMvcRequestBuilders.get(path);
	}

	static MockHttpServletRequestBuilder post(String path) {
		return MockMvcRequestBuilders.post(path);
	}

	void post(String path, String json, int expectedStatus) throws Exception {
		perform(MockMvcRequestBuilders.post(path).contentType(MediaType.APPLICATION_JSON).content(json))
			.andExpect(status().is(expectedStatus));
	}

	ResultActions perform(MockHttpServletRequestBuilder request) throws Exception {
		return mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + access));
	}

	String body(MockHttpServletRequestBuilder request) throws Exception {
		return perform(request).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
	}

}
