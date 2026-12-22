package com.glucomate.record.web;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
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
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import com.glucomate.support.IntegrationTest;
import com.glucomate.support.LogAssertions;
import com.glucomate.support.TestClock;
import com.glucomate.support.TestUsers;
import com.jayway.jsonpath.JsonPath;

/**
 * GET /timeline?date= (13번). 지금은 서울 2026-12-16 15:00.
 */
@IntegrationTest
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
@DisplayName("하루 타임라인 API")
class TimelineIntegrationTest {

	/** 서울 2026-12-16 15:00 */
	static final Instant NOW = Instant.parse("2026-12-16T06:00:00Z");

	@Autowired
	MockMvc mockMvc;

	@Autowired
	TestClock clock;

	TestUsers users;

	String access;

	@BeforeEach
	void setUp() throws Exception {
		clock.setInstant(NOW);
		users = new TestUsers(mockMvc);
		access = users.consented();
	}

	@Nested
	@DisplayName("완료 기준: 자정 근처 기록")
	class Midnight {

		@Test
		@DisplayName("서울 12/15 23:59 식사는 12/15에, 12/16 00:00 혈당은 12/16에 나온다")
		void seoul() throws Exception {
			long meal = meal("DINNER", "2026-12-15T23:59:00+09:00", "야식", "APP");
			long glucose = glucose(120, "2026-12-16T00:00:00+09:00", "OTHER");

			timeline("2026-12-15").andExpect(status().isOk())
				.andExpect(jsonPath("$.items[*].id").value(contains((int) meal)));
			timeline("2026-12-16").andExpect(status().isOk())
				.andExpect(jsonPath("$.items[*].id").value(contains((int) glucose)));
		}

		@Test
		@DisplayName("뉴욕 사용자의 12/15 22:00(서울 12/16 12:00) 기록은 12/15 타임라인에 나오고 12/16에는 없다")
		void newYork() throws Exception {
			patch("/users/me/profile", "{\"timezone\": \"America/New_York\"}").andExpect(status().isOk());
			long meal = meal("DINNER", "2026-12-15T22:00:00-05:00", "피자", "APP");

			timeline("2026-12-15").andExpect(jsonPath("$.timezone").value("America/New_York"))
				.andExpect(jsonPath("$.items[*].id").value(contains((int) meal)));
			timeline("2026-12-16").andExpect(jsonPath("$.items").value(empty()));
		}
	}

	@Nested
	@DisplayName("하루 기록")
	class Day {

		@Test
		@DisplayName("공복 값은 맨 위에, 식사 · 운동 · 짝에 쓰이지 않은 혈당은 시간순 항목으로 나온다")
		void wholeDay() throws Exception {
			long fasting = glucose(98, "2026-12-16T07:00:00+09:00", "FASTING");
			long breakfast = meal("BREAKFAST", "2026-12-16T07:30:00+09:00", null, "NOTIFICATION");
			long after = glucose(150, "2026-12-16T09:30:00+09:00", "AFTER_MEAL");
			long walk = exercise("2026-12-16T09:00:00+09:00");
			long extra = glucose(110, "2026-12-16T14:00:00+09:00", "OTHER");

			timeline("2026-12-16").andExpect(status().isOk())
				.andExpect(jsonPath("$.date").value("2026-12-16"))
				.andExpect(jsonPath("$.timezone").value("Asia/Seoul"))
				.andExpect(jsonPath("$.fasting.recordId").value(fasting))
				.andExpect(jsonPath("$.fasting.valueMgDl").value(98))
				.andExpect(jsonPath("$.items[*].type").value(contains("MEAL", "EXERCISE", "GLUCOSE")))
				.andExpect(jsonPath("$.items[*].id").value(contains((int) breakfast, (int) walk, (int) extra)))
				.andExpect(jsonPath("$.items[0].mealType").value("BREAKFAST"))
				.andExpect(jsonPath("$.items[0].source").value("NOTIFICATION"))
				.andExpect(jsonPath("$.items[0].needsMenu").value(true))
				.andExpect(jsonPath("$.items[0].pair.before.id").value(fasting))
				.andExpect(jsonPath("$.items[0].pair.after.id").value(after))
				.andExpect(jsonPath("$.items[0].pair.after.valueMgDl").value(150))
				.andExpect(jsonPath("$.items[0].pair.riseMgDl").value(52))
				.andExpect(jsonPath("$.items[0].pair.exerciseAfterMeal").value(true))
				.andExpect(jsonPath("$.items[0].pair.otherMealBetween").value(false))
				.andExpect(jsonPath("$.items[1].kind").value("WALK"))
				.andExpect(jsonPath("$.items[1].durationMin").value(30))
				.andExpect(jsonPath("$.items[2].valueMgDl").value(110))
				.andExpect(jsonPath("$.items[2].context").value("OTHER"))
				.andExpect(jsonPath("$.items[2].pairedMealId").value(nullValue()));
		}

		@Test
		@DisplayName("메뉴가 있는 식사는 needsMenu가 false, 짝이 없으면 pair가 null")
		void mealWithMenuNoPair() throws Exception {
			meal("LUNCH", "2026-12-16T12:00:00+09:00", "비빔밥", "APP");

			timeline("2026-12-16").andExpect(jsonPath("$.items[0].menuText").value("비빔밥"))
				.andExpect(jsonPath("$.items[0].needsMenu").value(false))
				.andExpect(jsonPath("$.items[0].pair").value(nullValue()));
		}

		@Test
		@DisplayName("전날 23:00 저녁과 오늘 01:00 혈당: 전날 저녁의 pair.after로, 오늘은 pairedMealId가 붙은 혈당 항목으로")
		void pairAcrossMidnight() throws Exception {
			long dinner = meal("DINNER", "2026-12-15T23:00:00+09:00", "치킨", "APP");
			long glucose = glucose(170, "2026-12-16T01:00:00+09:00", "AFTER_MEAL");

			timeline("2026-12-15").andExpect(jsonPath("$.items[0].id").value(dinner))
				.andExpect(jsonPath("$.items[0].pair.after.id").value(glucose))
				.andExpect(jsonPath("$.items[0].pair.after.measuredAt").value("2026-12-15T16:00:00Z"));
			timeline("2026-12-16").andExpect(jsonPath("$.items[0].type").value("GLUCOSE"))
				.andExpect(jsonPath("$.items[0].id").value(glucose))
				.andExpect(jsonPath("$.items[0].pairedMealId").value(dinner));
		}

		@Test
		@DisplayName("자정을 넘는 짝의 식후 혈당을 지우면 전날 저녁의 pair가 없어진다 (PR #26 리뷰)")
		void deletedPairGlucoseAcrossMidnight() throws Exception {
			long dinner = meal("DINNER", "2026-12-15T23:00:00+09:00", "치킨", "APP");
			long glucose = glucose(170, "2026-12-16T01:00:00+09:00", "AFTER_MEAL");
			mockMvc.perform(MockMvcRequestBuilders.delete("/glucose-records/" + glucose)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + access)).andExpect(status().isNoContent());

			timeline("2026-12-15").andExpect(jsonPath("$.items[0].id").value(dinner))
				.andExpect(jsonPath("$.items[0].pair").value(nullValue()));
		}

		@Test
		@DisplayName("기록이 없는 날은 공복 값이 null, 항목이 빈 목록")
		void emptyDay() throws Exception {
			timeline("2026-12-10").andExpect(status().isOk())
				.andExpect(jsonPath("$.fasting").value(nullValue()))
				.andExpect(jsonPath("$.items").value(empty()));
		}
	}

	@Nested
	@DisplayName("앱 표시용 값 (#36)")
	class Display {

		@Test
		@DisplayName("식후 알림 시각이 아직 오지 않았으면 식사 항목의 postMealAlarmAt에 담는다")
		void upcomingAlarm() throws Exception {
			meal("LUNCH", "2026-12-16T14:00:00+09:00", "비빔밥", "APP");

			timeline("2026-12-16").andExpect(jsonPath("$.items[0].postMealAlarmAt").value("2026-12-16T07:00:00Z"));
		}

		@Test
		@DisplayName("식후 알림 시각이 지났으면 postMealAlarmAt은 null")
		void passedAlarm() throws Exception {
			var socialToken = "fake-" + UUID.randomUUID();
			access = users.consented(socialToken);
			meal("LUNCH", "2026-12-16T14:00:00+09:00", "비빔밥", "APP");
			clock.setInstant(Instant.parse("2026-12-16T07:00:01Z"));
			access = users.loggedIn(socialToken); // 시계를 옮기면 Access 토큰(30분)이 만료되어 다시 로그인

			timeline("2026-12-16").andExpect(jsonPath("$.items[0].postMealAlarmAt").value(nullValue()));
		}

		@Test
		@DisplayName("식사 70분 뒤 시작한 운동은 afterMeal이 true")
		void exerciseAfterMeal() throws Exception {
			meal("LUNCH", "2026-12-16T12:00:00+09:00", "비빔밥", "APP");
			exercise("2026-12-16T13:10:00+09:00");

			timeline("2026-12-16").andExpect(jsonPath("$.items[1].type").value("EXERCISE"))
				.andExpect(jsonPath("$.items[1].afterMeal").value(true));
		}

		@Test
		@DisplayName("앞선 120분 안에 식사가 없으면 afterMeal이 false")
		void exerciseWithoutMeal() throws Exception {
			meal("BREAKFAST", "2026-12-16T07:00:00+09:00", "토스트", "APP");
			exercise("2026-12-16T09:01:00+09:00");

			timeline("2026-12-16").andExpect(jsonPath("$.items[1].type").value("EXERCISE"))
				.andExpect(jsonPath("$.items[1].afterMeal").value(false));
		}

		@Test
		@DisplayName("전날 23:30 식사 뒤 00:30 운동도 afterMeal이 true (자정 넘김)")
		void acrossMidnight() throws Exception {
			meal("DINNER", "2026-12-15T23:30:00+09:00", "라면", "APP");
			exercise("2026-12-16T00:30:00+09:00");

			timeline("2026-12-16").andExpect(jsonPath("$.items[0].type").value("EXERCISE"))
				.andExpect(jsonPath("$.items[0].afterMeal").value(true));
		}

		@Test
		@DisplayName("삭제한 식사는 식후 운동 판단에 쓰지 않는다")
		void deletedMeal() throws Exception {
			long lunch = meal("LUNCH", "2026-12-16T12:00:00+09:00", "비빔밥", "APP");
			exercise("2026-12-16T13:00:00+09:00");
			mockMvc.perform(MockMvcRequestBuilders.delete("/meal-records/" + lunch)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + access)).andExpect(status().isNoContent());

			timeline("2026-12-16").andExpect(jsonPath("$.items[0].type").value("EXERCISE"))
				.andExpect(jsonPath("$.items[0].afterMeal").value(false));
		}

	}

	@Nested
	@DisplayName("보이지 않는 기록")
	class Hidden {

		@Test
		@DisplayName("삭제한 기록은 나오지 않는다")
		void deleted() throws Exception {
			long meal = meal("LUNCH", "2026-12-16T12:00:00+09:00", "비빔밥", "APP");
			mockMvc.perform(MockMvcRequestBuilders.delete("/meal-records/" + meal)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + access)).andExpect(status().isNoContent());

			timeline("2026-12-16").andExpect(jsonPath("$.items").value(empty()));
		}

		@Test
		@DisplayName("다른 사용자의 기록은 나오지 않는다")
		void otherUser() throws Exception {
			var mine = access;
			access = users.consented();
			glucose(120, "2026-12-16T12:00:00+09:00", "OTHER");
			access = mine;

			timeline("2026-12-16").andExpect(jsonPath("$.items").value(empty()));
		}
	}

	@Nested
	@DisplayName("요청")
	class Request {

		@Test
		@DisplayName("date가 없으면 400 VALIDATION_FAILED")
		void missingDate() throws Exception {
			mockMvc.perform(get("/timeline").header(HttpHeaders.AUTHORIZATION, "Bearer " + access))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
		}

		@Test
		@DisplayName("날짜가 아니라 시각을 보내면 400 VALIDATION_FAILED")
		void dateTime() throws Exception {
			timeline("2026-12-16T00:00:00+09:00").andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
		}

		@Test
		@DisplayName("표현할 수 있는 마지막 날짜면 500이 아니라 400이고 errors 항목은 date (PR #26 리뷰)")
		void lastRepresentableDate() throws Exception {
			timeline("+999999999-12-31").andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
				.andExpect(jsonPath("$.errors[0].field").value("date"));
		}

		@Test
		@DisplayName("민감정보 동의를 철회해도 조회할 수 있다")
		void consentRevoked() throws Exception {
			glucose(120, "2026-12-16T12:00:00+09:00", "OTHER");
			mockMvc.perform(MockMvcRequestBuilders.post("/users/me/consents")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"consents\": [{\"type\": \"SENSITIVE_HEALTH\", \"version\": \"2026-12-01\", \"agreed\": false}]}"))
				.andExpect(status().isOk());

			timeline("2026-12-16").andExpect(status().isOk())
				.andExpect(jsonPath("$.items[0].valueMgDl").value(120));
		}

		@Test
		@DisplayName("조회해도 로그에 혈당 수치가 남지 않는다")
		void noValueInLogs(CapturedOutput output) throws Exception {
			glucose(487, "2026-12-16T12:00:00+09:00", "OTHER");
			int before = output.getAll().length();

			timeline("2026-12-16").andExpect(jsonPath("$.items[0].valueMgDl").value(487));
			timeline("2026-12-16T00:00:00+09:00").andExpect(status().isBadRequest());

			LogAssertions.assertNoValue(output.getAll().substring(before), 487);
		}
	}

	// ---- 도우미 ----

	ResultActions timeline(String date) throws Exception {
		return mockMvc.perform(get("/timeline").param("date", date).header(HttpHeaders.AUTHORIZATION, "Bearer " + access));
	}

	long meal(String mealType, String eatenAt, String menu, String source) throws Exception {
		var json = "{\"clientRequestId\": \"" + UUID.randomUUID() + "\", \"mealType\": \"" + mealType
				+ "\", \"eatenAt\": \"" + eatenAt + "\", \"source\": \"" + source + "\""
				+ (menu == null ? "" : ", \"menuText\": \"" + menu + "\"") + "}";
		return idOf(post("/meal-records", json));
	}

	long glucose(int value, String measuredAt, String context) throws Exception {
		var json = "{\"clientRequestId\": \"" + UUID.randomUUID() + "\", \"valueMgDl\": " + value
				+ ", \"measuredAt\": \"" + measuredAt + "\", \"context\": \"" + context + "\"}";
		return idOf(post("/glucose-records", json));
	}

	long exercise(String startedAt) throws Exception {
		var json = "{\"clientRequestId\": \"" + UUID.randomUUID() + "\", \"kind\": \"WALK\", \"startedAt\": \""
				+ startedAt + "\", \"durationMin\": 30, \"intensity\": \"LIGHT\"}";
		return idOf(post("/exercise-records", json));
	}

	ResultActions post(String path, String json) throws Exception {
		return mockMvc
			.perform(MockMvcRequestBuilders.post(path)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
				.contentType(MediaType.APPLICATION_JSON)
				.content(json))
			.andExpect(status().isCreated());
	}

	ResultActions patch(String path, String json) throws Exception {
		return mockMvc.perform(MockMvcRequestBuilders.patch(path)
			.header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
			.contentType(MediaType.APPLICATION_JSON)
			.content(json));
	}

	static long idOf(ResultActions result) throws Exception {
		return ((Number) JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
	}

}
