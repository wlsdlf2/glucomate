package com.glucomate.record.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Arrays;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.glucomate.record.GlucoseRecorded;
import com.glucomate.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;

@IntegrationTest
@AutoConfigureMockMvc
@RecordApplicationEvents
@DisplayName("혈당 기록 생성")
class GlucoseRecordIntegrationTest {

	/** TestClock 기본 시각(2026-12-16T00:00Z = 서울 09:00)보다 30분 전 */
	static final String MEASURED_AT = "2026-12-16T08:30:00+09:00";

	/** 로그 · 응답에 남으면 안 되는 값. 우연히 겹치지 않을 만큼 드문 값으로 */
	static final int REJECTED_VALUE = 5873;

	static final String SECRET_MEMO = "비밀메모-Q7X";

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JwtDecoder jwtDecoder;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	ApplicationEvents events;

	@Test
	@DisplayName("저장하면 201이고 저장한 값 · pairedMealId(null) · safetyNotice(null)를 돌려준다")
	void created() throws Exception {
		postGlucose(consentedUser(), body(UUID.randomUUID(), 168, MEASURED_AT, "AFTER_MEAL", "저녁 후"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").isNumber())
				.andExpect(jsonPath("$.valueMgDl").value(168))
				.andExpect(jsonPath("$.measuredAt").value("2026-12-15T23:30:00Z"))
				.andExpect(jsonPath("$.context").value("AFTER_MEAL"))
				.andExpect(jsonPath("$.memo").value("저녁 후"))
				.andExpect(jsonPath("$.pairedMealId").value(nullValue()))
				.andExpect(jsonPath("$.safetyNotice").value(nullValue()));
	}

	@Test
	@DisplayName("낮은 수치(65)를 저장하면 safetyNotice에 LOW_GLUCOSE 코드를 담는다")
	void lowNotice() throws Exception {
		postGlucose(consentedUser(), body(UUID.randomUUID(), 65, MEASURED_AT, "FASTING", null))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.safetyNotice").value("LOW_GLUCOSE"));
	}

	@Nested
	@DisplayName("입력 검증")
	@ExtendWith(OutputCaptureExtension.class)
	class Validation {

		@Test
		@DisplayName("수치 · 메모가 범위 밖이면 400 VALIDATION_FAILED이고 errors에 항목별 코드를 담는다")
		void fieldCodes() throws Exception {
			postGlucose(consentedUser(), body(UUID.randomUUID(), 601, MEASURED_AT, "FASTING", "가".repeat(201)))
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
					.andExpect(jsonPath("$.errors[*].field").value(containsInAnyOrder("valueMgDl", "memo")))
					.andExpect(jsonPath("$.errors[*].code")
							.value(containsInAnyOrder("GLUCOSE_VALUE_OUT_OF_RANGE", "MEMO_TOO_LONG")));
		}

		@Test
		@DisplayName("측정 시각이 서버 시각 + 5분을 넘으면 errors에 RECORDED_AT_IN_FUTURE")
		void future() throws Exception {
			postGlucose(consentedUser(), body(UUID.randomUUID(), 120, "2026-12-16T09:05:01+09:00", "FASTING", null))
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.errors[0].field").value("measuredAt"))
					.andExpect(jsonPath("$.errors[0].code").value("RECORDED_AT_IN_FUTURE"));
		}

		@Test
		@DisplayName("필수 항목(clientRequestId · valueMgDl · measuredAt · context)이 없으면 400 VALIDATION_FAILED")
		void requiredFields() throws Exception {
			postGlucose(consentedUser(), "{}")
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
					.andExpect(jsonPath("$.errors[*].field")
							.value(containsInAnyOrder("clientRequestId", "valueMgDl", "measuredAt", "context")));
		}

		@Test
		@DisplayName("없는 측정 구분이면 400 VALIDATION_FAILED")
		void unknownContext() throws Exception {
			postGlucose(consentedUser(), body(UUID.randomUUID(), 120, MEASURED_AT, "AFTER_LUNCH", null))
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
		}

		@Test
		@DisplayName("거부한 요청의 응답과 로그에 혈당 수치 · 메모가 남지 않는다")
		void noHealthDataInResponseOrLog(CapturedOutput output) throws Exception {
			var response = postGlucose(consentedUser(),
					body(UUID.randomUUID(), REJECTED_VALUE, MEASURED_AT, "FASTING", SECRET_MEMO + "가".repeat(200)))
					.andExpect(status().isBadRequest())
					.andReturn().getResponse().getContentAsString();

			assertThat(response).doesNotContain(String.valueOf(REJECTED_VALUE)).doesNotContain(SECRET_MEMO);
			assertThat(output.getAll()).doesNotContain(String.valueOf(REJECTED_VALUE)).doesNotContain(SECRET_MEMO);
		}

	}

	@Nested
	@DisplayName("동의")
	class Consent {

		@Test
		@DisplayName("민감정보 동의를 철회하면 403 HEALTH_CONSENT_REVOKED이고 저장되지 않는다")
		void revoked() throws Exception {
			var access = consentedUser();
			mockMvc.perform(post("/users/me/consents").header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"consents\": [{\"type\": \"SENSITIVE_HEALTH\", \"version\": \"2026-12\", \"agreed\": false}]}"))
					.andExpect(status().isOk());
			var key = UUID.randomUUID();

			postGlucose(access, body(key, 120, MEASURED_AT, "FASTING", null))
					.andExpect(status().isForbidden())
					.andExpect(jsonPath("$.code").value("HEALTH_CONSENT_REVOKED"));

			assertThat(countByKey(key)).isZero();
		}

		@Test
		@DisplayName("필수 동의 전이면 403 CONSENT_REQUIRED")
		void requiredConsent() throws Exception {
			postGlucose(loggedInUser(), body(UUID.randomUUID(), 120, MEASURED_AT, "FASTING", null))
					.andExpect(status().isForbidden())
					.andExpect(jsonPath("$.code").value("CONSENT_REQUIRED"));
		}

	}

	@Nested
	@DisplayName("이벤트")
	class Event {

		@Test
		@DisplayName("저장하면 GlucoseRecorded를 발행한다 (기록 ID · 사용자 · 측정 시각 · 구분)")
		void published() throws Exception {
			var access = consentedUser();
			var response = postGlucose(access, body(UUID.randomUUID(), 168, MEASURED_AT, "AFTER_MEAL", null))
					.andExpect(status().isCreated())
					.andReturn().getResponse().getContentAsString();
			long recordId = ((Number) JsonPath.read(response, "$.id")).longValue();

			assertThat(events.stream(GlucoseRecorded.class)).singleElement().satisfies(event -> {
				assertThat(event.recordId()).isEqualTo(recordId);
				assertThat(event.userId()).isEqualTo(userIdOf(access));
				assertThat(event.measuredAt()).hasToString("2026-12-15T23:30:00Z");
				assertThat(event.context()).isEqualTo("AFTER_MEAL");
			});
		}

		@Test
		@DisplayName("저장에 실패하면 GlucoseRecorded를 발행하지 않는다")
		void notPublishedOnFailure() throws Exception {
			postGlucose(consentedUser(), body(UUID.randomUUID(), 601, MEASURED_AT, "FASTING", null))
					.andExpect(status().isBadRequest());

			assertThat(events.stream(GlucoseRecorded.class)).isEmpty();
		}

		@Test
		@DisplayName("GlucoseRecorded에는 혈당 수치가 없다 (받는 쪽이 수치에 따라 보상을 바꿀 수 없게)")
		void noGlucoseValue() {
			var fields = Arrays.stream(GlucoseRecorded.class.getRecordComponents()).map(c -> c.getName()).toList();

			assertThat(fields).containsExactlyInAnyOrder("recordId", "userId", "measuredAt", "context");
		}

	}

	static String body(UUID key, int value, String measuredAt, String context, String memo) {
		return "{\"clientRequestId\": \"" + key + "\", \"valueMgDl\": " + value + ", \"measuredAt\": \"" + measuredAt
				+ "\", \"context\": \"" + context + "\"" + (memo == null ? "" : ", \"memo\": \"" + memo + "\"") + "}";
	}

	ResultActions postGlucose(String access, String json) throws Exception {
		return mockMvc.perform(post("/glucose-records").header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
				.contentType(MediaType.APPLICATION_JSON)
				.content(json));
	}

	int countByKey(UUID key) {
		return jdbc.queryForObject("select count(*) from glucose_records where client_request_id = ?", Integer.class,
				key);
	}

	String loggedInUser() throws Exception {
		var body = mockMvc.perform(post("/auth/kakao/login").contentType(MediaType.APPLICATION_JSON)
				.content("{\"socialToken\": \"fake-" + UUID.randomUUID() + "\"}"))
				.andReturn().getResponse().getContentAsString();
		return JsonPath.read(body, "$.accessToken");
	}

	String consentedUser() throws Exception {
		var access = loggedInUser();
		var consents = String.join(", ", item("AGE_14_OR_OLDER"), item("TERMS"), item("PRIVACY"),
				item("SENSITIVE_HEALTH"));
		mockMvc.perform(post("/users/me/consents").header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"consents\": [" + consents + "]}"))
				.andExpect(status().isOk());
		return access;
	}

	static String item(String type) {
		return "{\"type\": \"" + type + "\", \"version\": \"2026-12\", \"agreed\": true}";
	}

	long userIdOf(String access) {
		return Long.parseLong(jwtDecoder.decode(access).getSubject());
	}

}
