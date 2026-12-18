package com.glucomate.record.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.glucomate.record.PostMealAlarmChanged;
import com.glucomate.support.IntegrationTest;
import com.glucomate.support.TestUsers;
import com.jayway.jsonpath.JsonPath;

/**
 * 식사 수정 · 삭제와 식후 알림 상태. 알림 시각이 바뀔 때만 순번을 1 올려 PostMealAlarmChanged를 발행한다.
 */
@IntegrationTest
@AutoConfigureMockMvc
@RecordApplicationEvents
@DisplayName("식사 기록 수정 · 삭제")
class MealRecordUpdateDeleteTest {

	/** TestClock 기본 시각(2026-12-16T00:00Z = 서울 09:00)보다 30분 전. 알림은 + 120분 = 01:30Z */
	static final String EATEN_AT = "2026-12-16T08:30:00+09:00";

	static final String ALARM_AT = "2026-12-16T01:30:00Z";

	/** 알림 시각(08:00 서울)이 이미 지난 식사 */
	static final String LATE_EATEN_AT = "2026-12-16T06:00:00+09:00";

	static final String SECRET_MENU = "비밀메뉴-K2V";

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	ApplicationEvents events;

	TestUsers users;

	String access;

	@BeforeEach
	void setUp() throws Exception {
		users = new TestUsers(mockMvc);
		access = users.consented();
	}

	@Test
	@DisplayName("끼니 · 식사 시각 · 메뉴 · 탄수화물을 바꾸면 바뀐 값을 돌려준다")
	void updated() throws Exception {
		long id = meal(EATEN_AT, "APP");

		update(id, body(0, "LUNCH", EATEN_AT, "비빔밥", null, "HIGH")).andExpect(status().isOk())
			.andExpect(jsonPath("$.mealType").value("LUNCH"))
			.andExpect(jsonPath("$.menuText").value("비빔밥"))
			.andExpect(jsonPath("$.carbsLevel").value("HIGH"))
			.andExpect(jsonPath("$.version").value(1));
	}

	@Test
	@DisplayName("메뉴 · 탄수화물을 보내지 않으면 비운다")
	void clearOptional() throws Exception {
		long id = meal(EATEN_AT, "APP");
		update(id, body(0, "DINNER", EATEN_AT, "김밥", 60, null)).andExpect(status().isOk());

		update(id, body(1, "DINNER", EATEN_AT, null, null, null)).andExpect(status().isOk())
			.andExpect(jsonPath("$.menuText").value(nullValue()))
			.andExpect(jsonPath("$.carbsG").value(nullValue()));
	}

	@Test
	@DisplayName("source는 바꿀 수 없다: 알림 버튼으로 만든 기록은 APP을 보내도 NOTIFICATION")
	void sourceNotEditable() throws Exception {
		long id = meal(EATEN_AT, "NOTIFICATION");

		update(id, body(0, "DINNER", EATEN_AT, "김밥", null, null).replace("}", ", \"source\": \"APP\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.source").value("NOTIFICATION"));
	}

	@Nested
	@DisplayName("식후 알림")
	class Alarm {

		@Test
		@DisplayName("식사 시각을 15분 늦추면 postMealAlarmAt도 15분 늦어지고 PostMealAlarmChanged(새 시각, 순번 2)를 발행한다")
		void eatenAtChanged() throws Exception {
			long id = meal(EATEN_AT, "APP");
			events.clear();

			update(id, body(0, "DINNER", "2026-12-16T08:45:00+09:00", null, null, null)).andExpect(status().isOk())
				.andExpect(jsonPath("$.postMealAlarmAt").value("2026-12-16T01:45:00Z"));

			assertThat(events.stream(PostMealAlarmChanged.class)).singleElement().satisfies(event -> {
				assertThat(event.mealRecordId()).isEqualTo(id);
				assertThat(event.alarmAt()).hasToString("2026-12-16T01:45:00Z");
				assertThat(event.sequence()).isEqualTo(2);
			});
			assertThat(alarmSequenceOf(id)).isEqualTo(2);
		}

		@Test
		@DisplayName("메뉴만 바꾸면 알림 시각 · 순번이 그대로이고 PostMealAlarmChanged를 발행하지 않는다")
		void menuOnly() throws Exception {
			long id = meal(EATEN_AT, "APP");
			events.clear();

			update(id, body(0, "DINNER", EATEN_AT, "김밥", null, null)).andExpect(status().isOk())
				.andExpect(jsonPath("$.postMealAlarmAt").value(ALARM_AT));

			assertThat(events.stream(PostMealAlarmChanged.class)).isEmpty();
			assertThat(alarmSequenceOf(id)).isEqualTo(1);
		}

		@Test
		@DisplayName("식후 알림 시간을 90분으로 바꾼 뒤에도, 식사 시각을 그대로 두면 알림은 처음 시각 그대로")
		void profileChangedButEatenAtSame() throws Exception {
			long id = meal(EATEN_AT, "APP");
			changeAlarmMinutes(90);

			update(id, body(0, "DINNER", EATEN_AT, "김밥", null, null)).andExpect(status().isOk())
				.andExpect(jsonPath("$.postMealAlarmAt").value(ALARM_AT));
		}

		@Test
		@DisplayName("식사 시각을 바꾸면 지금의 식후 알림 시간(90분)으로 다시 계산한다")
		void recalculatedWithCurrentProfile() throws Exception {
			long id = meal(EATEN_AT, "APP");
			changeAlarmMinutes(90);

			update(id, body(0, "DINNER", "2026-12-16T08:45:00+09:00", null, null, null)).andExpect(status().isOk())
				.andExpect(jsonPath("$.postMealAlarmAt").value("2026-12-16T01:15:00Z"));
		}

		@Test
		@DisplayName("새 알림 시각이 이미 지난 때로 바꾸면 postMealAlarmAt은 null이고 PostMealAlarmChanged(없음, 순번 2)")
		void movedToPast() throws Exception {
			long id = meal(EATEN_AT, "APP");
			events.clear();

			update(id, body(0, "DINNER", LATE_EATEN_AT, null, null, null)).andExpect(status().isOk())
				.andExpect(jsonPath("$.postMealAlarmAt").value(nullValue()));

			assertThat(events.stream(PostMealAlarmChanged.class)).singleElement().satisfies(event -> {
				assertThat(event.alarmAt()).isNull();
				assertThat(event.sequence()).isEqualTo(2);
			});
		}

		@Test
		@DisplayName("알림이 없던 식사의 시각을 최근으로 바꾸면 PostMealAlarmChanged(새 시각, 순번 1)")
		void noneToAlarm() throws Exception {
			long id = meal(LATE_EATEN_AT, "APP");
			events.clear();

			update(id, body(0, "DINNER", EATEN_AT, null, null, null)).andExpect(status().isOk())
				.andExpect(jsonPath("$.postMealAlarmAt").value(ALARM_AT));

			assertThat(events.stream(PostMealAlarmChanged.class)).singleElement().satisfies(event -> {
				assertThat(event.alarmAt()).hasToString(ALARM_AT);
				assertThat(event.sequence()).isEqualTo(1);
			});
		}

		@Test
		@DisplayName("알림이 있던 식사를 삭제하면 PostMealAlarmChanged(없음, 순번 2)를 발행하고 순번을 저장한다")
		void deletedWithAlarm() throws Exception {
			long id = meal(EATEN_AT, "APP");
			events.clear();

			remove(id).andExpect(status().isNoContent());

			assertThat(events.stream(PostMealAlarmChanged.class)).singleElement().satisfies(event -> {
				assertThat(event.mealRecordId()).isEqualTo(id);
				assertThat(event.alarmAt()).isNull();
				assertThat(event.sequence()).isEqualTo(2);
			});
			assertThat(alarmSequenceOf(id)).isEqualTo(2);
		}

		@Test
		@DisplayName("알림이 없던 식사를 삭제하면 PostMealAlarmChanged를 발행하지 않는다")
		void deletedWithoutAlarm() throws Exception {
			long id = meal(LATE_EATEN_AT, "APP");
			events.clear();

			remove(id).andExpect(status().isNoContent());

			assertThat(events.stream(PostMealAlarmChanged.class)).isEmpty();
		}

		@Test
		@DisplayName("수정에 실패하면(400 · 409) PostMealAlarmChanged를 발행하지 않는다")
		void notPublishedOnFailure() throws Exception {
			long id = meal(EATEN_AT, "APP");
			events.clear();

			update(id, body(0, "DINNER", "2026-12-16T08:45:00+09:00", null, 501, null))
				.andExpect(status().isBadRequest());
			update(id, body(3, "DINNER", "2026-12-16T08:45:00+09:00", null, null, null))
				.andExpect(status().isConflict());

			assertThat(events.stream(PostMealAlarmChanged.class)).isEmpty();
			assertThat(alarmSequenceOf(id)).isEqualTo(1);
		}

	}

	@Nested
	@DisplayName("입력 검증 (생성과 같은 규칙)")
	@ExtendWith(OutputCaptureExtension.class)
	class Validation {

		@Test
		@DisplayName("메뉴 101자 · 탄수화물 501g이면 400 VALIDATION_FAILED이고 errors에 두 항목")
		void ranges() throws Exception {
			long id = meal(EATEN_AT, "APP");

			update(id, body(0, "DINNER", EATEN_AT, "가".repeat(101), 501, null)).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[*].field").value(containsInAnyOrder("menuText", "carbsG")));
		}

		@Test
		@DisplayName("탄수화물 g와 레벨을 함께 보내면 400이고 errors 항목은 carbsG")
		void carbsBoth() throws Exception {
			long id = meal(EATEN_AT, "APP");

			update(id, body(0, "DINNER", EATEN_AT, null, 60, "HIGH")).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[0].field").value("carbsG"));
		}

		@Test
		@DisplayName("식사 시각이 서버 시각 + 5분을 넘으면 400 RECORDED_AT_IN_FUTURE")
		void future() throws Exception {
			long id = meal(EATEN_AT, "APP");

			update(id, body(0, "DINNER", "2026-12-16T09:05:01+09:00", null, null, null))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[0].field").value("eatenAt"))
				.andExpect(jsonPath("$.errors[0].code").value("RECORDED_AT_IN_FUTURE"));
		}

		@Test
		@DisplayName("필수 항목(version · mealType · eatenAt)이 없으면 400 VALIDATION_FAILED")
		void required() throws Exception {
			long id = meal(EATEN_AT, "APP");

			update(id, "{}").andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[*].field").value(containsInAnyOrder("version", "mealType", "eatenAt")));
		}

		@Test
		@DisplayName("거부한 수정(400) · version 충돌(409)의 응답과 로그에 메뉴가 남지 않는다")
		void noMenu(CapturedOutput output) throws Exception {
			long id = meal(EATEN_AT, "APP");

			var badRequest = update(id, body(0, "DINNER", EATEN_AT, SECRET_MENU + "가".repeat(100), null, null))
				.andExpect(status().isBadRequest())
				.andReturn()
				.getResponse()
				.getContentAsString();
			var conflict = update(id, body(9, "DINNER", EATEN_AT, SECRET_MENU, null, null))
				.andExpect(status().isConflict())
				.andReturn()
				.getResponse()
				.getContentAsString();

			assertThat(badRequest).doesNotContain(SECRET_MENU);
			assertThat(conflict).doesNotContain(SECRET_MENU);
			assertThat(output.getAll()).doesNotContain(SECRET_MENU);
		}

	}

	static String body(long version, String mealType, String eatenAt, String menu, Integer carbsG,
			String carbsLevel) {
		return "{\"version\": " + version + ", \"mealType\": \"" + mealType + "\", \"eatenAt\": \"" + eatenAt + "\""
				+ (menu == null ? "" : ", \"menuText\": \"" + menu + "\"")
				+ (carbsG == null ? "" : ", \"carbsG\": " + carbsG)
				+ (carbsLevel == null ? "" : ", \"carbsLevel\": \"" + carbsLevel + "\"") + "}";
	}

	long meal(String eatenAt, String source) throws Exception {
		var json = "{\"clientRequestId\": \"" + UUID.randomUUID() + "\", \"mealType\": \"DINNER\", \"eatenAt\": \""
				+ eatenAt + "\", \"source\": \"" + source + "\"}";
		var response = mockMvc
			.perform(post("/meal-records").header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
				.contentType(MediaType.APPLICATION_JSON)
				.content(json))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		return ((Number) JsonPath.read(response, "$.id")).longValue();
	}

	void changeAlarmMinutes(int minutes) throws Exception {
		mockMvc.perform(patch("/users/me/profile").header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"postMealAlarmMinutes\": " + minutes + "}")).andExpect(status().isOk());
	}

	ResultActions update(long id, String json) throws Exception {
		return mockMvc.perform(patch("/meal-records/" + id).header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
			.contentType(MediaType.APPLICATION_JSON)
			.content(json));
	}

	ResultActions remove(long id) throws Exception {
		return mockMvc.perform(delete("/meal-records/" + id).header(HttpHeaders.AUTHORIZATION, "Bearer " + access));
	}

	long alarmSequenceOf(long recordId) {
		return jdbc.queryForObject("select post_meal_alarm_seq from meal_records where id = ?", Long.class, recordId);
	}

}
