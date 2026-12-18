package com.glucomate.record.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.glucomate.support.IntegrationTest;
import com.glucomate.support.LogAssertions;
import com.glucomate.support.TestUsers;
import com.jayway.jsonpath.JsonPath;

@IntegrationTest
@AutoConfigureMockMvc
@DisplayName("혈당 기록 수정")
class GlucoseRecordUpdateTest {

	/** TestClock 기본 시각(2026-12-16T00:00Z = 서울 09:00)보다 30분 전 */
	static final String MEASURED_AT = "2026-12-16T08:30:00+09:00";

	/** 로그 · 응답에 남으면 안 되는 값. 로그의 시각 · traceId와 우연히 겹치지 않을 만큼 긴 값으로 */
	static final int REJECTED_VALUE = 987654;

	static final String SECRET_MEMO = "비밀메모-R8W";

	@Autowired
	MockMvc mockMvc;

	TestUsers users;

	String access;

	long id;

	@BeforeEach
	void setUp() throws Exception {
		users = new TestUsers(mockMvc);
		access = users.consented();
		var response = mockMvc
			.perform(post("/glucose-records").header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
				.contentType(MediaType.APPLICATION_JSON)
				.content(GlucoseRecordIntegrationTest.body(UUID.randomUUID(), 120, MEASURED_AT, "AFTER_MEAL", "점심 후")))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		id = ((Number) JsonPath.read(response, "$.id")).longValue();
	}

	@Test
	@DisplayName("수치 · 측정 시각 · 구분 · 메모를 바꾸면 바뀐 값을 돌려준다 (시각은 UTC)")
	void updated() throws Exception {
		update(body(0, 135, "2026-12-16T08:40:00+09:00", "BEFORE_MEAL", "다시 잼")).andExpect(status().isOk())
			.andExpect(jsonPath("$.valueMgDl").value(135))
			.andExpect(jsonPath("$.measuredAt").value("2026-12-15T23:40:00Z"))
			.andExpect(jsonPath("$.context").value("BEFORE_MEAL"))
			.andExpect(jsonPath("$.memo").value("다시 잼"))
			.andExpect(jsonPath("$.version").value(1));
	}

	@Test
	@DisplayName("메모를 보내지 않으면 메모를 비운다 (수정은 항목 전체를 보냄)")
	void clearMemo() throws Exception {
		update(body(0, 120, MEASURED_AT, "AFTER_MEAL", null)).andExpect(status().isOk())
			.andExpect(jsonPath("$.memo").value(nullValue()));
	}

	@Test
	@DisplayName("수치를 65로 바꾸면 안내 코드 LOW_GLUCOSE를 다시 계산해 준다")
	void safetyNotice() throws Exception {
		update(body(0, 65, MEASURED_AT, "AFTER_MEAL", null)).andExpect(status().isOk())
			.andExpect(jsonPath("$.safetyNotice").value("LOW_GLUCOSE"));
	}

	@Nested
	@DisplayName("입력 검증 (생성과 같은 규칙)")
	@ExtendWith(OutputCaptureExtension.class)
	class Validation {

		@ParameterizedTest(quoteTextArguments = false, name = "{0} mg/dL로 바꿀 수 있다")
		@ValueSource(ints = { 20, 600 })
		void valueAccepted(int value) throws Exception {
			update(body(0, value, MEASURED_AT, "AFTER_MEAL", null)).andExpect(status().isOk());
		}

		@ParameterizedTest(quoteTextArguments = false, name = "{0} mg/dL로 바꾸면 400 GLUCOSE_VALUE_OUT_OF_RANGE")
		@ValueSource(ints = { 19, 601 })
		void valueRejected(int value) throws Exception {
			update(body(0, value, MEASURED_AT, "AFTER_MEAL", null)).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[0].field").value("valueMgDl"))
				.andExpect(jsonPath("$.errors[0].code").value("GLUCOSE_VALUE_OUT_OF_RANGE"));
		}

		@Test
		@DisplayName("메모 201자는 400 MEMO_TOO_LONG")
		void memoTooLong() throws Exception {
			update(body(0, 120, MEASURED_AT, "AFTER_MEAL", "가".repeat(201))).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[0].field").value("memo"))
				.andExpect(jsonPath("$.errors[0].code").value("MEMO_TOO_LONG"));
		}

		@Test
		@DisplayName("측정 시각이 서버 시각 + 5분이면 바꿀 수 있고, 5분 1초면 400 RECORDED_AT_IN_FUTURE")
		void future() throws Exception {
			update(body(0, 120, "2026-12-16T09:05:01+09:00", "AFTER_MEAL", null)).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[0].field").value("measuredAt"))
				.andExpect(jsonPath("$.errors[0].code").value("RECORDED_AT_IN_FUTURE"));
			update(body(0, 120, "2026-12-16T09:05:00+09:00", "AFTER_MEAL", null)).andExpect(status().isOk());
		}

		@Test
		@DisplayName("필수 항목(version · valueMgDl · measuredAt · context)이 없으면 400 VALIDATION_FAILED")
		void required() throws Exception {
			update("{}").andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[*].field")
					.value(containsInAnyOrder("version", "valueMgDl", "measuredAt", "context")));
		}

		@Test
		@DisplayName("거부한 수정(400)의 응답과 로그에 수치 · 메모가 남지 않는다")
		void noValuesOnBadRequest(CapturedOutput output) throws Exception {
			var response = update(body(0, REJECTED_VALUE, MEASURED_AT, "AFTER_MEAL", SECRET_MEMO + "가".repeat(200)))
				.andExpect(status().isBadRequest())
				.andReturn()
				.getResponse()
				.getContentAsString();

			assertThat(response).doesNotContain(String.valueOf(REJECTED_VALUE)).doesNotContain(SECRET_MEMO);
			assertThat(output.getAll()).doesNotContain(SECRET_MEMO);
			LogAssertions.assertNoValue(output.getAll(), REJECTED_VALUE);
		}

		@Test
		@DisplayName("version 충돌(409)의 응답과 로그에 메모가 남지 않는다")
		void noValuesOnConflict(CapturedOutput output) throws Exception {
			var response = update(body(7, 120, MEASURED_AT, "AFTER_MEAL", SECRET_MEMO)).andExpect(status().isConflict())
				.andReturn()
				.getResponse()
				.getContentAsString();

			assertThat(response).doesNotContain(SECRET_MEMO);
			assertThat(output.getAll()).doesNotContain(SECRET_MEMO);
		}

	}

	static String body(long version, int value, String measuredAt, String context, String memo) {
		return "{\"version\": " + version + ", \"valueMgDl\": " + value + ", \"measuredAt\": \"" + measuredAt
				+ "\", \"context\": \"" + context + "\"" + (memo == null ? "" : ", \"memo\": \"" + memo + "\"") + "}";
	}

	ResultActions update(String json) throws Exception {
		return mockMvc.perform(patch("/glucose-records/" + id).header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
			.contentType(MediaType.APPLICATION_JSON)
			.content(json));
	}

}
