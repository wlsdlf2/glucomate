package com.glucomate.record.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Arrays;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.glucomate.record.ExerciseRecorded;
import com.glucomate.support.IntegrationTest;
import com.glucomate.support.TestUsers;
import com.jayway.jsonpath.JsonPath;

@IntegrationTest
@AutoConfigureMockMvc
@RecordApplicationEvents
@DisplayName("운동 기록 생성")
class ExerciseRecordIntegrationTest {

	/** TestClock 기본 시각(2026-12-16T00:00Z = 서울 09:00)보다 30분 전 */
	static final String STARTED_AT = "2026-12-16T08:30:00+09:00";

	@Autowired
	MockMvc mockMvc;

	TestUsers users;

	@Autowired
	JwtDecoder jwtDecoder;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	ApplicationEvents events;

	@BeforeEach
	void setUpUsers() {
		users = new TestUsers(mockMvc);
	}

	@Test
	@DisplayName("저장하면 201이고 저장한 값을 돌려준다")
	void created() throws Exception {
		postExercise(users.consented(), body(UUID.randomUUID(), "WALK", STARTED_AT, 30, "MODERATE"))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.id").isNumber())
			.andExpect(jsonPath("$.kind").value("WALK"))
			.andExpect(jsonPath("$.startedAt").value("2026-12-15T23:30:00Z"))
			.andExpect(jsonPath("$.durationMin").value(30))
			.andExpect(jsonPath("$.intensity").value("MODERATE"));
	}

	@Test
	@DisplayName("시작한 지 10분 된 60분 운동도 저장한다 (운동 중 기록)")
	void inProgress() throws Exception {
		postExercise(users.consented(), body(UUID.randomUUID(), "RUN", "2026-12-16T08:50:00+09:00", 60, "HARD"))
			.andExpect(status().isCreated());
	}

	@Nested
	@DisplayName("입력 검증")
	class Validation {

		@Test
		@DisplayName("운동 시간이 범위(1~600분) 밖이면 400 VALIDATION_FAILED이고 errors의 항목은 durationMin")
		void duration() throws Exception {
			postExercise(users.consented(), body(UUID.randomUUID(), "WALK", STARTED_AT, 0, "LIGHT"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
				.andExpect(jsonPath("$.errors[0].field").value("durationMin"))
				.andExpect(jsonPath("$.errors[0].code").value("VALIDATION_FAILED"));
		}

		@Test
		@DisplayName("시작 시각이 서버 시각 + 5분을 넘으면 errors에 RECORDED_AT_IN_FUTURE")
		void future() throws Exception {
			postExercise(users.consented(),
					body(UUID.randomUUID(), "WALK", "2026-12-16T09:05:01+09:00", 30, "LIGHT"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[0].field").value("startedAt"))
				.andExpect(jsonPath("$.errors[0].code").value("RECORDED_AT_IN_FUTURE"));
		}

		@Test
		@DisplayName("필수 항목(clientRequestId · kind · startedAt · durationMin · intensity)이 없으면 400 VALIDATION_FAILED")
		void requiredFields() throws Exception {
			postExercise(users.consented(), "{}").andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
				.andExpect(jsonPath("$.errors[*].field").value(
						containsInAnyOrder("clientRequestId", "kind", "startedAt", "durationMin", "intensity")));
		}

		@Test
		@DisplayName("없는 운동 종류면 400 VALIDATION_FAILED")
		void unknownKind() throws Exception {
			postExercise(users.consented(), body(UUID.randomUUID(), "SWIM", STARTED_AT, 30, "LIGHT"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
		}

	}

	@Nested
	@DisplayName("동의")
	class Consent {

		@Test
		@DisplayName("민감정보 동의를 철회하면 403 HEALTH_CONSENT_REVOKED이고 저장되지 않는다")
		void revoked() throws Exception {
			var access = users.consented();
			mockMvc.perform(post("/users/me/consents").header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
				.contentType(MediaType.APPLICATION_JSON)
				.content(
						"{\"consents\": [{\"type\": \"SENSITIVE_HEALTH\", \"version\": \"2026-12-01\", \"agreed\": false}]}"))
				.andExpect(status().isOk());
			var key = UUID.randomUUID();

			postExercise(access, body(key, "WALK", STARTED_AT, 30, "LIGHT")).andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("HEALTH_CONSENT_REVOKED"));

			assertThat(countByKey(key)).isZero();
		}

		@Test
		@DisplayName("필수 동의 전이면 403 CONSENT_REQUIRED")
		void requiredConsent() throws Exception {
			postExercise(users.loggedIn(), body(UUID.randomUUID(), "WALK", STARTED_AT, 30, "LIGHT"))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("CONSENT_REQUIRED"));
		}

	}

	@Nested
	@DisplayName("이벤트")
	class Event {

		@Test
		@DisplayName("저장하면 ExerciseRecorded를 발행한다 (기록 ID · 사용자 · 시작 시각 · 운동 시간)")
		void published() throws Exception {
			var access = users.consented();
			var response = postExercise(access, body(UUID.randomUUID(), "WALK", STARTED_AT, 15, "LIGHT"))
				.andExpect(status().isCreated())
				.andReturn()
				.getResponse()
				.getContentAsString();
			long recordId = ((Number) JsonPath.read(response, "$.id")).longValue();

			assertThat(events.stream(ExerciseRecorded.class)).singleElement().satisfies(event -> {
				assertThat(event.recordId()).isEqualTo(recordId);
				assertThat(event.userId()).isEqualTo(userIdOf(access));
				assertThat(event.startedAt()).hasToString("2026-12-15T23:30:00Z");
				assertThat(event.durationMin()).isEqualTo(15);
			});
		}

		@Test
		@DisplayName("저장에 실패하면 ExerciseRecorded를 발행하지 않는다")
		void notPublishedOnFailure() throws Exception {
			postExercise(users.consented(), body(UUID.randomUUID(), "WALK", STARTED_AT, 601, "LIGHT"))
				.andExpect(status().isBadRequest());

			assertThat(events.stream(ExerciseRecorded.class)).isEmpty();
		}

		@Test
		@DisplayName("ExerciseRecorded에는 시작 시각 · 운동 시간만 있다 (종류 · 강도 없음)")
		void fields() {
			var fields = Arrays.stream(ExerciseRecorded.class.getRecordComponents()).map(c -> c.getName()).toList();

			assertThat(fields).containsExactlyInAnyOrder("recordId", "userId", "startedAt", "durationMin", "recordedAt",
					"receivedAt");
		}

	}

	static String body(UUID key, String kind, String startedAt, int durationMin, String intensity) {
		return "{\"clientRequestId\": \"" + key + "\", \"kind\": \"" + kind + "\", \"startedAt\": \"" + startedAt
				+ "\", \"durationMin\": " + durationMin + ", \"intensity\": \"" + intensity + "\"}";
	}

	ResultActions postExercise(String access, String json) throws Exception {
		return mockMvc.perform(post("/exercise-records").header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
			.contentType(MediaType.APPLICATION_JSON)
			.content(json));
	}

	int countByKey(UUID key) {
		return jdbc.queryForObject("select count(*) from exercise_records where client_request_id = ?",
				Integer.class, key);
	}

	long userIdOf(String access) {
		return Long.parseLong(jwtDecoder.decode(access).getSubject());
	}

}
