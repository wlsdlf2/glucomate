package com.glucomate.record.web;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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

import com.glucomate.support.IntegrationTest;
import com.glucomate.support.TestUsers;
import com.jayway.jsonpath.JsonPath;

@IntegrationTest
@AutoConfigureMockMvc
@DisplayName("운동 기록 수정")
class ExerciseRecordUpdateTest {

	/** TestClock 기본 시각(2026-12-16T00:00Z = 서울 09:00)보다 30분 전 */
	static final String STARTED_AT = "2026-12-16T08:30:00+09:00";

	@Autowired
	MockMvc mockMvc;

	String access;

	long id;

	@BeforeEach
	void setUp() throws Exception {
		access = new TestUsers(mockMvc).consented();
		var response = mockMvc
			.perform(post("/exercise-records").header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
				.contentType(MediaType.APPLICATION_JSON)
				.content(ExerciseRecordIntegrationTest.body(UUID.randomUUID(), "WALK", STARTED_AT, 30, "LIGHT")))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		id = ((Number) JsonPath.read(response, "$.id")).longValue();
	}

	@Test
	@DisplayName("종류 · 시작 시각 · 운동 시간 · 강도를 바꾸면 바뀐 값을 돌려준다 (시각은 UTC)")
	void updated() throws Exception {
		update(body(0, "RUN", "2026-12-16T08:40:00+09:00", 20, "HARD")).andExpect(status().isOk())
			.andExpect(jsonPath("$.kind").value("RUN"))
			.andExpect(jsonPath("$.startedAt").value("2026-12-15T23:40:00Z"))
			.andExpect(jsonPath("$.durationMin").value(20))
			.andExpect(jsonPath("$.intensity").value("HARD"))
			.andExpect(jsonPath("$.version").value(1));
	}

	@ParameterizedTest(quoteTextArguments = false, name = "운동 시간 {0}분으로 바꿀 수 있다")
	@ValueSource(ints = { 1, 600 })
	void durationAccepted(int minutes) throws Exception {
		update(body(0, "WALK", STARTED_AT, minutes, "LIGHT")).andExpect(status().isOk());
	}

	@ParameterizedTest(quoteTextArguments = false, name = "운동 시간 {0}분으로 바꾸면 400이고 errors 항목은 durationMin")
	@ValueSource(ints = { 0, 601 })
	void durationRejected(int minutes) throws Exception {
		update(body(0, "WALK", STARTED_AT, minutes, "LIGHT")).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].field").value("durationMin"))
			.andExpect(jsonPath("$.errors[0].code").value("VALIDATION_FAILED"));
	}

	@Test
	@DisplayName("시작 시각이 서버 시각 + 5분을 넘으면 400 RECORDED_AT_IN_FUTURE")
	void future() throws Exception {
		update(body(0, "WALK", "2026-12-16T09:05:01+09:00", 30, "LIGHT")).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].field").value("startedAt"))
			.andExpect(jsonPath("$.errors[0].code").value("RECORDED_AT_IN_FUTURE"));
	}

	@Test
	@DisplayName("필수 항목(version · kind · startedAt · durationMin · intensity)이 없으면 400 VALIDATION_FAILED")
	void required() throws Exception {
		update("{}").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[*].field")
				.value(containsInAnyOrder("version", "kind", "startedAt", "durationMin", "intensity")));
	}

	static String body(long version, String kind, String startedAt, int durationMin, String intensity) {
		return "{\"version\": " + version + ", \"kind\": \"" + kind + "\", \"startedAt\": \"" + startedAt
				+ "\", \"durationMin\": " + durationMin + ", \"intensity\": \"" + intensity + "\"}";
	}

	ResultActions update(String json) throws Exception {
		return mockMvc.perform(patch("/exercise-records/" + id).header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
			.contentType(MediaType.APPLICATION_JSON)
			.content(json));
	}

}
