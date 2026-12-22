package com.glucomate.insight;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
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

/** 대시보드 API (docs/phase5-issues.md 49번). 지금은 서울 2026-12-16(수) 09:00 */
@IntegrationTest
@AutoConfigureMockMvc
@DisplayName("대시보드")
class DashboardIntegrationTest {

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
	@DisplayName("주간: 최근 7일의 공복 평균 · 추이 · 목표 범위 안 횟수, 식후 횟수, 기록한 날")
	void week() throws Exception {
		glucose("2026-12-10T00:00:00+09:00", 120, "FASTING");
		glucose("2026-12-09T23:59:00+09:00", 300, "FASTING");
		glucose("2026-12-16T07:00:00+09:00", 131, "FASTING");
		glucose("2026-12-16T08:30:00+09:00", 90, "FASTING");
		glucose("2026-12-12T14:00:00+09:00", 180, "AFTER_MEAL");
		glucose("2026-12-12T20:00:00+09:00", 181, "AFTER_MEAL");
		glucose("2026-12-09T14:00:00+09:00", 150, "AFTER_MEAL");

		summary("week").andExpect(status().isOk())
			.andExpect(jsonPath("$.from").value("2026-12-10"))
			.andExpect(jsonPath("$.to").value("2026-12-16"))
			.andExpect(jsonPath("$.days").value(7))
			.andExpect(jsonPath("$.recordedDays").value(3))
			.andExpect(jsonPath("$.fasting.target.min").value(80))
			.andExpect(jsonPath("$.fasting.target.max").value(130))
			.andExpect(jsonPath("$.fasting.averageMgDl").value(126))
			.andExpect(jsonPath("$.fasting.changeMgDl").isEmpty())
			.andExpect(jsonPath("$.fasting.inRangeCount").value(1))
			.andExpect(jsonPath("$.fasting.count").value(2))
			.andExpect(jsonPath("$.fasting.days[*].date", contains("2026-12-10", "2026-12-16")))
			.andExpect(jsonPath("$.fasting.days[*].valueMgDl", contains(120, 131)))
			.andExpect(jsonPath("$.postMeal.inRangeCount").value(1))
			.andExpect(jsonPath("$.postMeal.count").value(2))
			.andExpect(jsonPath("$.postMeal.averageMgDl").value(181));
	}

	@Test
	@DisplayName("월간은 오늘을 포함한 30일")
	void month() throws Exception {
		glucose("2026-11-17T07:00:00+09:00", 110, "FASTING");
		glucose("2026-11-16T07:00:00+09:00", 110, "FASTING");

		summary("month").andExpect(jsonPath("$.from").value("2026-11-17"))
			.andExpect(jsonPath("$.days").value(30))
			.andExpect(jsonPath("$.fasting.days", hasSize(1)));
	}

	@Test
	@DisplayName("복약: 먹었다고 체크한 수 / 그 기간의 몫. 만들기 전 날과 오늘 아직 체크하지 않은 것은 빼고, 지운 일정도 있던 날은 센다")
	void medication() throws Exception {
		long id = schedule("AFTER_BREAKFAST");
		summary("week").andExpect(jsonPath("$.medication.due").value(0));
		check(id, "2026-12-16", "TAKEN");
		clock.advance(Duration.ofDays(1));
		relogin();
		check(id, "2026-12-17", "MISSED");
		clock.advance(Duration.ofDays(2));
		relogin();

		// 16일 먹음 · 17일 안 먹음 · 18일 체크 안 함, 오늘(19일)은 아직
		summary("week").andExpect(jsonPath("$.medication.taken").value(1))
			.andExpect(jsonPath("$.medication.due").value(3));

		perform(delete("/medication-schedules/" + id)).andExpect(status().isNoContent());
		summary("week").andExpect(jsonPath("$.medication.due").value(3));
	}

	@Test
	@DisplayName("다른 사용자의 기록은 섞이지 않고, 기록이 없으면 평균은 비어 있다")
	void ownOnly() throws Exception {
		glucose("2026-12-16T07:00:00+09:00", 100, "FASTING");
		access = new TestUsers(mockMvc).consented();

		summary("week").andExpect(jsonPath("$.fasting.averageMgDl").isEmpty())
			.andExpect(jsonPath("$.recordedDays").value(0));
	}

	@Test
	@DisplayName("하루의 경계는 사용자 타임존을 따른다")
	void timezone() throws Exception {
		perform(patch("/users/me/profile").contentType(MediaType.APPLICATION_JSON)
			.content("{\"timezone\": \"America/New_York\"}")).andExpect(status().isOk());

		summary("week").andExpect(jsonPath("$.to").value("2026-12-15"));
	}

	@ParameterizedTest(name = "period={0}")
	@ValueSource(strings = { "year", "WEEK", "" })
	@DisplayName("week · month가 아니면 400")
	void invalidPeriod(String period) throws Exception {
		summary(period).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
	}

	void relogin() throws Exception {
		access = new TestUsers(mockMvc).loggedIn(social);
	}

	ResultActions summary(String period) throws Exception {
		return perform(get("/dashboard/summary").param("period", period));
	}

	void glucose(String measuredAt, int value, String context) throws Exception {
		perform(post("/glucose-records").contentType(MediaType.APPLICATION_JSON)
			.content("{\"clientRequestId\": \"%s\", \"valueMgDl\": %d, \"measuredAt\": \"%s\", \"context\": \"%s\"}"
				.formatted(UUID.randomUUID(), value, measuredAt, context)))
			.andExpect(status().isCreated());
	}

	long schedule(String slot) throws Exception {
		var body = perform(post("/medication-schedules").contentType(MediaType.APPLICATION_JSON)
			.content("{\"slot\": \"" + slot + "\", \"labels\": [], \"repeat\": \"DAILY\", \"daysOfWeek\": []}"))
			.andExpect(status().isCreated())
			.andReturn().getResponse().getContentAsString();
		return JsonPath.<Number>read(body, "$.id").longValue();
	}

	void check(long id, String date, String status) throws Exception {
		perform(put("/medication-logs").contentType(MediaType.APPLICATION_JSON)
			.content("{\"scheduleId\": %d, \"date\": \"%s\", \"status\": \"%s\", \"source\": \"HOME\"}"
				.formatted(id, date, status)))
			.andExpect(status().isOk());
	}

	ResultActions perform(MockHttpServletRequestBuilder request) throws Exception {
		return mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + access));
	}

}
