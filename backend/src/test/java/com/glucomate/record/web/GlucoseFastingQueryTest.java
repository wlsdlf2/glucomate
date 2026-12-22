package com.glucomate.record.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.glucomate.support.IntegrationTest;
import com.glucomate.support.LogAssertions;
import com.glucomate.support.TestUsers;
import com.jayway.jsonpath.JsonPath;

/**
 * 일별 공복 조회(GET /glucose-records/fasting)와 공복 자동 제안(GET /glucose-records/fasting-suggestion).
 * 하루 경계 · 8시간 경계의 세부 경우는 도메인 테스트에서, 여기서는 타임존 · DB 조회 · 응답 모양을 확인한다.
 */
@IntegrationTest
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
@DisplayName("공복 혈당 조회")
class GlucoseFastingQueryTest {

	@Autowired
	MockMvc mockMvc;

	TestUsers users;

	@BeforeEach
	void setUpUsers() {
		users = new TestUsers(mockMvc);
	}

	@Nested
	@DisplayName("일별 공복 값")
	class Daily {

		@Test
		@DisplayName("서울 날짜로 하루 1건(가장 이른 공복 기록)씩, 날짜 오름차순으로 준다")
		void onePerSeoulDay() throws Exception {
			var access = users.consented();
			long dec15 = glucose(access, 110, "2026-12-15T23:59:00+09:00", "FASTING");
			long dec16Early = glucose(access, 95, "2026-12-16T00:00:00+09:00", "FASTING");
			glucose(access, 99, "2026-12-16T07:00:00+09:00", "FASTING");

			fasting(access, "2026-12-15", "2026-12-16").andExpect(status().isOk())
				.andExpect(jsonPath("$.days[*].date").value(contains("2026-12-15", "2026-12-16")))
				.andExpect(jsonPath("$.days[*].recordId").value(contains((int) dec15, (int) dec16Early)))
				.andExpect(jsonPath("$.days[*].valueMgDl").value(contains(110, 95)))
				.andExpect(jsonPath("$.days[1].measuredAt").value("2026-12-15T15:00:00Z"));
		}

		@Test
		@DisplayName("from · to 날짜는 둘 다 포함하고, 그 밖의 날은 빠진다")
		void inclusiveDates() throws Exception {
			var access = users.consented();
			glucose(access, 100, "2026-12-13T23:59:00+09:00", "FASTING");
			glucose(access, 101, "2026-12-14T00:00:00+09:00", "FASTING");
			glucose(access, 102, "2026-12-15T23:59:00+09:00", "FASTING");
			glucose(access, 103, "2026-12-16T00:00:00+09:00", "FASTING");

			fasting(access, "2026-12-14", "2026-12-15")
				.andExpect(jsonPath("$.days[*].valueMgDl").value(contains(101, 102)));
		}

		@Test
		@DisplayName("사용자 타임존을 바꾸면 그 타임존의 날짜로 나눈다 (뉴욕이면 서울 23:59와 00:00이 같은 날)")
		void userTimezone() throws Exception {
			var access = users.consented();
			patchProfile(access, "{\"timezone\": \"America/New_York\"}");
			long earlier = glucose(access, 110, "2026-12-15T23:59:00+09:00", "FASTING");
			glucose(access, 95, "2026-12-16T00:00:00+09:00", "FASTING");

			fasting(access, "2026-12-15", "2026-12-15")
				.andExpect(jsonPath("$.days[*].recordId").value(contains((int) earlier)));
		}

		@Test
		@DisplayName("공복이 아닌 기록 · 삭제한 기록 · 남의 기록은 빠진다")
		void excluded() throws Exception {
			var access = users.consented();
			var other = users.consented();
			glucose(access, 90, "2026-12-15T06:00:00+09:00", "BEFORE_MEAL");
			long deleted = glucose(access, 91, "2026-12-15T06:30:00+09:00", "FASTING");
			long kept = glucose(access, 92, "2026-12-15T07:00:00+09:00", "FASTING");
			glucose(other, 80, "2026-12-15T05:00:00+09:00", "FASTING");
			mockMvc.perform(delete("/glucose-records/" + deleted).header(HttpHeaders.AUTHORIZATION, "Bearer " + access))
				.andExpect(status().isNoContent());

			fasting(access, "2026-12-15", "2026-12-15")
				.andExpect(jsonPath("$.days[*].recordId").value(contains((int) kept)));
		}

		@Test
		@DisplayName("측정 구분을 공복에서 바꾸면 그날의 공복 값에서 빠진다")
		void contextChangedAway() throws Exception {
			var access = users.consented();
			long changed = glucose(access, 90, "2026-12-15T06:00:00+09:00", "FASTING");
			long kept = glucose(access, 92, "2026-12-15T07:00:00+09:00", "FASTING");
			mockMvc.perform(patch("/glucose-records/" + changed).header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
				.contentType(MediaType.APPLICATION_JSON)
				.content(GlucoseRecordUpdateTest.body(0, 90, "2026-12-15T06:00:00+09:00", "OTHER", null)))
				.andExpect(status().isOk());

			fasting(access, "2026-12-15", "2026-12-15")
				.andExpect(jsonPath("$.days[*].recordId").value(contains((int) kept)));
		}

	}

	@Nested
	@DisplayName("기간 요약")
	class Summary {

		@Test
		@DisplayName("일별 공복 값의 평균(정수 반올림)과 목표 범위(80~130) 안 비율(%)을 준다")
		void averageAndInRange() throws Exception {
			var access = users.consented();
			glucose(access, 80, "2026-12-14T07:00:00+09:00", "FASTING");
			glucose(access, 131, "2026-12-15T07:00:00+09:00", "FASTING");
			glucose(access, 130, "2026-12-16T07:00:00+09:00", "FASTING");
			// 그날 두 번째 공복 기록은 집계에 들어가지 않는다
			glucose(access, 300, "2026-12-16T09:00:00+09:00", "FASTING");

			fasting(access, "2026-12-14", "2026-12-16")
				.andExpect(jsonPath("$.averageMgDl").value(114)) // (80 + 131 + 130) / 3 = 113.67
				.andExpect(jsonPath("$.inRangePercent").value(67)) // 2 / 3
				.andExpect(jsonPath("$.target.min").value(80))
				.andExpect(jsonPath("$.target.max").value(130));
		}

		@Test
		@DisplayName("목표 범위를 바꾸면 지금 프로필의 목표로 비율을 계산한다")
		void currentTarget() throws Exception {
			var access = users.consented();
			patchProfile(access, "{\"fastingTarget\": {\"min\": 90, \"max\": 120}}");
			glucose(access, 80, "2026-12-15T07:00:00+09:00", "FASTING");
			glucose(access, 100, "2026-12-16T07:00:00+09:00", "FASTING");

			fasting(access, "2026-12-15", "2026-12-16").andExpect(jsonPath("$.inRangePercent").value(50))
				.andExpect(jsonPath("$.target.min").value(90))
				.andExpect(jsonPath("$.target.max").value(120));
		}

		@Test
		@DisplayName("기간에 공복 기록이 없으면 빈 목록, 평균 · 비율은 null")
		void empty() throws Exception {
			fasting(users.consented(), "2026-12-15", "2026-12-16").andExpect(status().isOk())
				.andExpect(jsonPath("$.days").isEmpty())
				.andExpect(jsonPath("$.averageMgDl").value(nullValue()))
				.andExpect(jsonPath("$.inRangePercent").value(nullValue()));
		}

	}

	@Nested
	@DisplayName("조회 조건 검증")
	class Validation {

		@Test
		@DisplayName("from · to가 없으면 400 VALIDATION_FAILED")
		void missing() throws Exception {
			send(users.consented(), get("/glucose-records/fasting")).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
		}

		@Test
		@DisplayName("날짜가 아니라 시각을 보내면 400 VALIDATION_FAILED")
		void dateTimeInsteadOfDate() throws Exception {
			fasting(users.consented(), "2026-12-15T00:00:00+09:00", "2026-12-16").andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
		}

		@Test
		@DisplayName("to가 from보다 앞이면 400이고 errors 항목은 to")
		void reversed() throws Exception {
			fasting(users.consented(), "2026-12-16", "2026-12-15").andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[0].field").value("to"))
				.andExpect(jsonPath("$.errors[0].code").value("VALIDATION_FAILED"));
		}

		@Test
		@DisplayName("92일은 조회되고, 93일이면 400이고 errors 항목은 to")
		void maxDays() throws Exception {
			var access = users.consented();
			fasting(access, "2026-10-01", "2026-12-31").andExpect(status().isOk());
			fasting(access, "2026-10-01", "2027-01-01").andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[0].field").value("to"));
		}

		@Test
		@DisplayName("to가 표현할 수 있는 마지막 날짜면 500이 아니라 400이고 errors 항목은 to")
		void lastRepresentableDate() throws Exception {
			fasting(users.consented(), "+999999999-12-31", "+999999999-12-31").andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
				.andExpect(jsonPath("$.errors[0].field").value("to"));
		}

	}

	@Nested
	@DisplayName("공복 자동 제안")
	class Suggestion {

		@Test
		@DisplayName("그날 첫 측정이고 마지막 식사 8시간 후면 suggested: true")
		void eightHours() throws Exception {
			var access = users.consented();
			meal(access, "2026-12-15T23:00:00+09:00");

			suggestion(access, "2026-12-16T07:00:00+09:00").andExpect(status().isOk())
				.andExpect(jsonPath("$.suggested").value(true));
		}

		@Test
		@DisplayName("마지막 식사 7시간 59분 후면 suggested: false")
		void sevenFiftyNine() throws Exception {
			var access = users.consented();
			meal(access, "2026-12-15T23:01:00+09:00");

			suggestion(access, "2026-12-16T07:00:00+09:00").andExpect(jsonPath("$.suggested").value(false));
		}

		@Test
		@DisplayName("측정 시각보다 늦은 식사는 무시한다")
		void laterMealIgnored() throws Exception {
			var access = users.consented();
			meal(access, "2026-12-15T20:00:00+09:00");
			meal(access, "2026-12-16T07:30:00+09:00");

			suggestion(access, "2026-12-16T07:00:00+09:00").andExpect(jsonPath("$.suggested").value(true));
		}

		@Test
		@DisplayName("같은 날 더 이른 혈당 기록이 있으면 suggested: false")
		void notFirstOfDay() throws Exception {
			var access = users.consented();
			meal(access, "2026-12-15T20:00:00+09:00");
			glucose(access, 100, "2026-12-16T06:00:00+09:00", "OTHER");

			suggestion(access, "2026-12-16T07:00:00+09:00").andExpect(jsonPath("$.suggested").value(false));
		}

		@Test
		@DisplayName("삭제한 식사 · 혈당 기록과 남의 기록은 세지 않는다")
		void excluded() throws Exception {
			var access = users.consented();
			var other = users.consented();
			meal(access, "2026-12-15T20:00:00+09:00");
			long deletedMeal = meal(access, "2026-12-16T05:00:00+09:00");
			long deletedGlucose = glucose(access, 100, "2026-12-16T06:00:00+09:00", "OTHER");
			mockMvc.perform(delete("/meal-records/" + deletedMeal).header(HttpHeaders.AUTHORIZATION, "Bearer " + access))
				.andExpect(status().isNoContent());
			mockMvc
				.perform(delete("/glucose-records/" + deletedGlucose).header(HttpHeaders.AUTHORIZATION,
						"Bearer " + access))
				.andExpect(status().isNoContent());
			meal(other, "2026-12-16T05:00:00+09:00");
			glucose(other, 100, "2026-12-16T06:00:00+09:00", "OTHER");

			suggestion(access, "2026-12-16T07:00:00+09:00").andExpect(jsonPath("$.suggested").value(true));
		}

		@Test
		@DisplayName("식사 기록이 없으면 suggested: false")
		void noMeals() throws Exception {
			suggestion(users.consented(), "2026-12-16T07:00:00+09:00").andExpect(jsonPath("$.suggested").value(false));
		}

		@Test
		@DisplayName("measuredAt이 없거나 오프셋 없는 시각이면 400 VALIDATION_FAILED")
		void badMeasuredAt() throws Exception {
			var access = users.consented();
			send(access, get("/glucose-records/fasting-suggestion")).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
			suggestion(access, "2026-12-16T07:00:00").andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
		}

	}

	@Test
	@DisplayName("민감정보 동의를 철회해도 공복 조회는 된다 (열람은 정보주체 권리)")
	void allowedAfterConsentRevoked() throws Exception {
		var access = users.consented();
		glucose(access, 100, "2026-12-15T07:00:00+09:00", "FASTING");
		mockMvc.perform(post("/users/me/consents").header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"consents\": [{\"type\": \"SENSITIVE_HEALTH\", \"version\": \"2026-12-01\", \"agreed\": false}]}"))
			.andExpect(status().isOk());

		fasting(access, "2026-12-15", "2026-12-15").andExpect(status().isOk())
			.andExpect(jsonPath("$.days.length()").value(1));
	}

	@Test
	@DisplayName("조회해도 로그에 혈당 수치가 남지 않는다")
	void noValueInLogs(CapturedOutput output) throws Exception {
		var access = users.consented();
		glucose(access, 587, "2026-12-15T07:00:00+09:00", "FASTING");
		int before = output.length();

		fasting(access, "2026-12-15", "2026-12-15").andExpect(jsonPath("$.days[0].valueMgDl").value(587));
		fasting(access, "2026-12-16", "2026-12-15").andExpect(status().isBadRequest());

		LogAssertions.assertNoValue(output.toString().substring(before), 587);
	}

	ResultActions fasting(String access, String from, String to) throws Exception {
		return send(access, get("/glucose-records/fasting").param("from", from).param("to", to));
	}

	ResultActions suggestion(String access, String measuredAt) throws Exception {
		return send(access, get("/glucose-records/fasting-suggestion").param("measuredAt", measuredAt));
	}

	ResultActions send(String access, MockHttpServletRequestBuilder request) throws Exception {
		return mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + access));
	}

	void patchProfile(String access, String json) throws Exception {
		mockMvc.perform(patch("/users/me/profile").header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
			.contentType(MediaType.APPLICATION_JSON)
			.content(json)).andExpect(status().isOk());
	}

	long glucose(String access, int value, String measuredAt, String context) throws Exception {
		return idOf(mockMvc.perform(post("/glucose-records").header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
			.contentType(MediaType.APPLICATION_JSON)
			.content(GlucoseRecordIntegrationTest.body(UUID.randomUUID(), value, measuredAt, context, null)))
			.andExpect(status().isCreated()));
	}

	long meal(String access, String eatenAt) throws Exception {
		return idOf(mockMvc.perform(post("/meal-records").header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
			.contentType(MediaType.APPLICATION_JSON)
			.content(MealRecordIntegrationTest.body(UUID.randomUUID(), eatenAt, null, null, null)))
			.andExpect(status().isCreated()));
	}

	static long idOf(ResultActions result) throws Exception {
		return ((Number) JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
	}

}
