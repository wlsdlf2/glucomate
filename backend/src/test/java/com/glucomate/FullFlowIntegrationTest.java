package com.glucomate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.awaitility.Awaitility;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import com.glucomate.insight.application.InsightRecomputeService;
import com.glucomate.support.IntegrationTest;
import com.glucomate.support.TestClock;
import com.glucomate.support.TestUsers;
import com.jayway.jsonpath.JsonPath;

/** 앱이 부르는 순서 그대로 한 사용자의 처음부터 끝까지 (docs/phase5-issues.md 51번). 시작은 서울 2026-12-16 09:00 */
@IntegrationTest
@AutoConfigureMockMvc
@DisplayName("전체 흐름")
class FullFlowIntegrationTest {

	static final Instant START = Instant.parse("2026-12-16T00:00:00Z");

	@Autowired
	MockMvc mockMvc;

	@Autowired
	TestClock clock;

	@Autowired
	InsightRecomputeService insights;

	final String social = "fake-" + UUID.randomUUID();

	String access;

	@Test
	@DisplayName("가입 → 기록 → 인사이트 → 한 주 실험 → 결과 → 별사탕으로 방 꾸미기 → 탈퇴")
	void wholeLoop() throws Exception {
		access = new TestUsers(mockMvc).consented(social);
		awaitBalance(10);

		// 닷새 동안 같은 점심을 먹고 식전 · 식후를 잰다
		for (int day = 0; day < 5; day++) {
			at(day, 3);
			glucose("BEFORE_MEAL", 100);
			call(HttpMethod.POST, "/meal-records", """
					{"clientRequestId": "%s", "mealType": "LUNCH", "eatenAt": "%s", "menuText": "비빔밥", "carbLevel": "HIGH"}"""
				.formatted(UUID.randomUUID(), clock.instant()), status().isCreated());
			at(day, 5);
			glucose("AFTER_MEAL", 160);
		}
		String timeline = get("/timeline?date=2026-12-20");
		assertThat(JsonPath.<List<?>>read(timeline, "$.items")).isNotEmpty();

		long userId = ((Number) read("/users/me", "$.id")).longValue();
		Awaitility.await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> {
			insights.recompute(userId);
			assertThat(this.<List<?>>read("/insights", "$.items")).isNotEmpty();
		});

		// 제안을 받아 한 주 뒤 결과를 본다
		int mission = this.<List<Integer>>read("/missions", "$.items[?(@.status == 'SUGGESTED')].id").getFirst();
		call(HttpMethod.POST, "/missions/" + mission + "/accept", null, status().isOk());
		at(13, 3);
		int before = read("/wallet", "$.balance");
		String result = get("/missions/" + mission + "/result");
		assertThat(JsonPath.<String>read(result, "$.message")).isNotBlank();
		awaitBalance(before + 10);
		assertThat(this.<String>read("/dashboard/summary?period=month", "$.to")).isEqualTo("2026-12-29");

		// 모은 별사탕으로 사서 놓는다
		assertThat((int) read("/wallet", "$.balance")).isGreaterThanOrEqualTo(25);
		call(HttpMethod.POST, "/shop/purchases",
				"{\"itemCode\": \"FRAME_STAR\", \"clientRequestId\": \"%s\"}".formatted(UUID.randomUUID()),
				status().isCreated());
		call(HttpMethod.PUT, "/room/placements/WALL_LEFT", "{\"itemCode\": \"FRAME_STAR\"}", status().isOk());
		assertThat(get("/room")).contains("frame_star");
		assertThat(this.<List<String>>read("/reward-ledger", "$.items[*].reason")).contains("PURCHASE", "MISSION_RESULT",
				"PAIR_COMPLETED", "WELCOME");

		// 탈퇴하면 토큰이 끊기고, 다시 가입하면 새 사용자다
		call(HttpMethod.DELETE, "/users/me", null, status().isNoContent());
		call(HttpMethod.GET, "/wallet", null, status().isUnauthorized());
		access = new TestUsers(mockMvc).consented(social);
		assertThat(((Number) read("/users/me", "$.id")).longValue()).isNotEqualTo(userId);
		assertThat(this.<List<?>>read("/glucose-records?from=2026-12-01T00:00:00Z&to=2026-12-31T00:00:00Z", "$.items")).isEmpty();
	}

	/** 그날 서울 09:00 + hours로 옮기고 다시 로그인한다 (Access 토큰은 30분) */
	void at(int day, int hours) throws Exception {
		clock.setInstant(START.plus(Duration.ofDays(day)).plus(Duration.ofHours(hours)));
		access = new TestUsers(mockMvc).loggedIn(social);
	}

	void glucose(String context, int value) throws Exception {
		call(HttpMethod.POST, "/glucose-records", """
				{"clientRequestId": "%s", "valueMgDl": %d, "measuredAt": "%s", "context": "%s"}"""
			.formatted(UUID.randomUUID(), value, clock.instant(), context), status().isCreated());
	}

	/** 지급은 저장 뒤 따로 처리된다 */
	void awaitBalance(int atLeast) {
		Awaitility.await().atMost(Duration.ofSeconds(10))
			.untilAsserted(() -> assertThat((int) read("/wallet", "$.balance")).isGreaterThanOrEqualTo(atLeast));
	}

	String get(String path) throws Exception {
		return call(HttpMethod.GET, path, null, status().isOk());
	}

	<T> T read(String path, String json) throws Exception {
		return JsonPath.read(get(path), json);
	}

	String call(HttpMethod method, String path, String body, ResultMatcher expected) throws Exception {
		var request = MockMvcRequestBuilders.request(method, path).header(HttpHeaders.AUTHORIZATION, "Bearer " + access);
		if (body != null) {
			request.contentType(MediaType.APPLICATION_JSON).content(body);
		}
		return mockMvc.perform(request).andExpect(expected).andReturn().getResponse()
			.getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
	}

}
