package com.glucomate.notification;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.glucomate.support.IntegrationTest;
import com.glucomate.support.TestClock;
import com.glucomate.support.TestUsers;
import com.jayway.jsonpath.JsonPath;

/** 복귀 환영 (docs/phase5-issues.md 50번). 시작은 서울 2026-12-16 09:00 */
@IntegrationTest
@AutoConfigureMockMvc
@DisplayName("복귀 환영")
class ComebackIntegrationTest {

	@Autowired
	MockMvc mockMvc;

	@Autowired
	TestClock clock;

	String social;

	String access;

	@BeforeEach
	void setUp() throws Exception {
		social = "fake-" + UUID.randomUUID();
		access = new TestUsers(mockMvc).consented(social);
	}

	@Test
	@DisplayName("마지막 기록에서 7일째까지는 보이지 않고 8일째부터 보인다")
	void fromEighthDay() throws Exception {
		record();
		after(7);
		due(false);
		after(1);

		due(true).andExpect(jsonPath("$.lastRecordedOn").value("2026-12-16"));
	}

	@Test
	@DisplayName("한 번 보면 그 공백에는 다시 보이지 않고, 다시 기록한 뒤 또 쉬면 보인다")
	void oncePerGap() throws Exception {
		record();
		after(8);
		perform(post("/comeback/check")).andExpect(status().isNoContent());
		due(false);
		after(20);
		due(false);

		record();
		after(8);
		due(true);
	}

	@Test
	@DisplayName("돌아와서 지난 시각의 식사를 적어도 쉰 것으로 보지 않는다: 먹은 시각이 아니라 적은 시각으로 센다")
	void backfilledRecordCounts() throws Exception {
		record();
		after(8);
		perform(post("/comeback/check")).andExpect(status().isNoContent());
		after(1);

		record(clock.instant().minus(Duration.ofDays(5)));

		due(false).andExpect(jsonPath("$.lastRecordedOn").value("2026-12-25"));
		after(7);
		due(false);
		after(1);
		due(true);
	}

	@Test
	@DisplayName("가입만 하고 기록한 적이 없으면 보이지 않는다")
	void neverRecorded() throws Exception {
		after(30);

		due(false).andExpect(jsonPath("$.lastRecordedOn").isEmpty());
	}

	@Test
	@DisplayName("약만 챙긴 사람도 쉰 것이 아니다: 복약 체크도 마지막 기록으로 센다")
	void medicationCounts() throws Exception {
		record();
		after(8);
		var body = perform(post("/medication-schedules").contentType(MediaType.APPLICATION_JSON)
			.content("{\"slot\": \"BEDTIME\", \"labels\": [], \"repeat\": \"DAILY\", \"daysOfWeek\": []}"))
			.andReturn().getResponse().getContentAsString();
		perform(put("/medication-logs").contentType(MediaType.APPLICATION_JSON)
			.content("{\"scheduleId\": %s, \"date\": \"2026-12-24\", \"status\": \"TAKEN\", \"source\": \"HOME\"}"
				.formatted(JsonPath.<Object>read(body, "$.id"))))
			.andExpect(status().isOk());

		due(false);
	}

	@Test
	@DisplayName("건강정보 동의를 철회했으면 보이지 않는다")
	void healthRevoked() throws Exception {
		record();
		perform(post("/users/me/consents").contentType(MediaType.APPLICATION_JSON)
			.content("{\"consents\":[{\"type\":\"SENSITIVE_HEALTH\",\"version\":\"2026-12-01\",\"agreed\":false}]}"))
			.andExpect(status().isOk());
		after(8);

		due(false);
	}

	void record() throws Exception {
		record(clock.instant());
	}

	void record(Instant eatenAt) throws Exception {
		perform(post("/meal-records").contentType(MediaType.APPLICATION_JSON)
			.content("{\"clientRequestId\": \"%s\", \"mealType\": \"BREAKFAST\", \"eatenAt\": \"%s\"}"
				.formatted(UUID.randomUUID(), eatenAt)))
			.andExpect(status().isCreated());
	}

	void after(int days) throws Exception {
		clock.advance(Duration.ofDays(days));
		access = new TestUsers(mockMvc).loggedIn(social);
	}

	ResultActions due(boolean expected) throws Exception {
		return perform(get("/comeback")).andExpect(status().isOk()).andExpect(jsonPath("$.due").value(expected));
	}

	ResultActions perform(MockHttpServletRequestBuilder request) throws Exception {
		return mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + access));
	}

}
