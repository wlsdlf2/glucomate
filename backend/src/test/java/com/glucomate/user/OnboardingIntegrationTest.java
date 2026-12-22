package com.glucomate.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import org.awaitility.Awaitility;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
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
@DisplayName("남은 온보딩 (기본 정보 · 생활 시간 · 완료)")
class OnboardingIntegrationTest {

	static final Instant NOW = Instant.parse("2026-12-15T22:00:00Z");

	@Autowired
	MockMvc mockMvc;

	@Autowired
	TestClock clock;

	@Autowired
	JdbcTemplate jdbc;

	String access;

	long userId;

	@BeforeEach
	void setUp() throws Exception {
		clock.setInstant(NOW);
		access = new TestUsers(mockMvc).consentedOnly("fake-" + UUID.randomUUID());
		var body = perform(get("/users/me")).andReturn().getResponse().getContentAsString();
		userId = ((Number) JsonPath.read(body, "$.id")).longValue();
	}

	@Test
	@DisplayName("필수 동의만 마쳤으면 온보딩 전이고, 기본 정보는 아직 비어 있다")
	void notYet() throws Exception {
		perform(get("/users/me")).andExpect(jsonPath("$.onboardingCompleted").value(false))
			.andExpect(jsonPath("$.profile.diabetesType").doesNotExist())
			.andExpect(jsonPath("$.profile.primaryMeasure").doesNotExist())
			.andExpect(jsonPath("$.profile.usesMedication").doesNotExist());
	}

	@Test
	@DisplayName("당뇨 유형 · 주로 재는 쪽 · 복약 여부를 저장하고, 안 먹는 끼니는 시각을 비웠다가 시각을 보내면 다시 먹는 끼니")
	void profile() throws Exception {
		perform(patch("/users/me/profile", """
				{"diabetesType": "TYPE2", "primaryMeasure": "FASTING", "usesMedication": false,
				 "measureFrequency": "LESS_THAN_DAILY", "skippedMeals": ["BREAKFAST"]}"""))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.profile.diabetesType").value("TYPE2"))
			.andExpect(jsonPath("$.profile.primaryMeasure").value("FASTING"))
			.andExpect(jsonPath("$.profile.usesMedication").value(false))
			.andExpect(jsonPath("$.profile.breakfastTime").doesNotExist())
			.andExpect(jsonPath("$.profile.lunchTime").value("12:30:00"));

		perform(patch("/users/me/profile", "{\"breakfastTime\": \"08:30\"}")).andExpect(status().isOk())
			.andExpect(jsonPath("$.profile.breakfastTime").value("08:30:00"));
	}

	@Test
	@DisplayName("모르는 당뇨 유형 · 주로 재는 쪽 · 안 먹는 끼니(간식 등)는 400이고 아무것도 바꾸지 않는다")
	void invalid() throws Exception {
		perform(patch("/users/me/profile", "{\"diabetesType\": \"TYPE3\", \"usesMedication\": true}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].field").value("diabetesType"));
		perform(patch("/users/me/profile", "{\"primaryMeasure\": \"BEDTIME\"}")).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].field").value("primaryMeasure"));
		perform(patch("/users/me/profile", "{\"skippedMeals\": [\"SNACK\"]}")).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].field").value("skippedMeals"));

		perform(get("/users/me")).andExpect(jsonPath("$.profile.usesMedication").doesNotExist());
	}

	@Test
	@DisplayName("같은 요청에서 끼니 시각을 보내면서 그 끼니를 안 먹는다고 하면 400이고 아무것도 바꾸지 않는다")
	void contradictingMeal() throws Exception {
		perform(patch("/users/me/profile", "{\"breakfastTime\": \"09:00\", \"skippedMeals\": [\"BREAKFAST\"]}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].field").value("skippedMeals"));

		perform(get("/users/me")).andExpect(jsonPath("$.profile.breakfastTime").value("08:00:00"));
	}

	@Test
	@DisplayName("온보딩을 마치면 완료로 바뀌고 시작 선물 +10을 한 번 받는다 (다시 보내도 그대로)")
	void complete() throws Exception {
		perform(post("/users/me/onboarding")).andExpect(status().isOk())
			.andExpect(jsonPath("$.onboardingCompleted").value(true));
		perform(post("/users/me/onboarding")).andExpect(status().isOk());

		Awaitility.await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(jdbc.queryForObject(
				"select count(*) from reward_ledger where user_id = ? and reason = 'WELCOME'", Integer.class, userId))
			.isEqualTo(1));
	}

	@Test
	@DisplayName("필수 동의만으로는 시작 선물을 주지 않는다")
	void noWelcomeBeforeOnboarding() throws Exception {
		Thread.sleep(500);

		assertThat(jdbc.queryForObject("select count(*) from reward_ledger where user_id = ? and reason = 'WELCOME'",
				Integer.class, userId))
			.isZero();
	}

	ResultActions perform(MockHttpServletRequestBuilder request) throws Exception {
		return mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + access));
	}

	static MockHttpServletRequestBuilder get(String path) {
		return MockMvcRequestBuilders.get(path);
	}

	static MockHttpServletRequestBuilder post(String path) {
		return MockMvcRequestBuilders.post(path);
	}

	static MockHttpServletRequestBuilder patch(String path, String json) {
		return MockMvcRequestBuilders.patch(path).contentType(MediaType.APPLICATION_JSON).content(json);
	}

}
