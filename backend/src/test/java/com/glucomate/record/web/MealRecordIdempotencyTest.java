package com.glucomate.record.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.glucomate.record.MealRecorded;
import com.glucomate.record.PostMealAlarmChanged;
import com.glucomate.support.IntegrationTest;
import com.glucomate.support.TestUsers;
import com.jayway.jsonpath.JsonPath;

@IntegrationTest
@AutoConfigureMockMvc
@RecordApplicationEvents
@ExtendWith(OutputCaptureExtension.class)
@DisplayName("식사 기록 멱등 (clientRequestId)")
class MealRecordIdempotencyTest {

	static final String EATEN_AT = "2026-12-16T08:30:00+09:00";

	/** 식사 시각 + 기본 식후 알림 120분 */
	static final String ALARM_AT = "2026-12-16T01:30:00Z";

	@Autowired
	MockMvc mockMvc;

	TestUsers users;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	ApplicationEvents events;

	@BeforeEach
	void setUpUsers() {
		users = new TestUsers(mockMvc);
	}

	@Test
	@DisplayName("같은 키 + 같은 내용을 다시 보내면 200이고 기존 기록을 돌려준다 (1건)")
	void sameContent() throws Exception {
		var access = users.consented();
		var key = UUID.randomUUID();
		var first = idOf(postMeal(access, body(key, "김밥", "MEDIUM", null, null)).andExpect(status().isCreated()));

		postMeal(access, body(key, "김밥", "MEDIUM", null, null)).andExpect(status().isOk())
			.andExpect(jsonPath("$.id").value(first))
			.andExpect(jsonPath("$.menuText").value("김밥"))
			.andExpect(jsonPath("$.postMealAlarmAt").value(ALARM_AT));

		assertThat(countByKey(key)).isEqualTo(1);
	}

	@Test
	@DisplayName("알림 버튼 형식(메뉴 없음 · NOTIFICATION)을 다시 보내도 200이고 1건이다")
	void sameNotificationRequest() throws Exception {
		var access = users.consented();
		var key = UUID.randomUUID();
		var first = idOf(postMeal(access, body(key, null, "MEDIUM", "NOTIFICATION", null))
			.andExpect(status().isCreated()));

		postMeal(access, body(key, null, "MEDIUM", "NOTIFICATION", null)).andExpect(status().isOk())
			.andExpect(jsonPath("$.id").value(first));

		assertThat(countByKey(key)).isEqualTo(1);
	}

	@Test
	@DisplayName("source를 처음엔 생략하고 다시 보낼 때 APP으로 보내도 같은 내용으로 본다")
	void defaultSourceIsApp() throws Exception {
		var access = users.consented();
		var key = UUID.randomUUID();
		postMeal(access, body(key, "김밥", null, null, null)).andExpect(status().isCreated());

		postMeal(access, body(key, "김밥", null, "APP", null)).andExpect(status().isOk());
	}

	@Test
	@DisplayName("알림 버튼으로 저장한 기록을 source 없이 다시 보내도 같은 내용으로 본다 (서버가 채운 기본값은 비교하지 않음)")
	void sourceOmittedOnRetry() throws Exception {
		var access = users.consented();
		var key = UUID.randomUUID();
		var first = idOf(postMeal(access, body(key, null, "MEDIUM", "NOTIFICATION", null))
			.andExpect(status().isCreated()));

		postMeal(access, body(key, null, "MEDIUM", null, null)).andExpect(status().isOk())
			.andExpect(jsonPath("$.id").value(first))
			.andExpect(jsonPath("$.source").value("NOTIFICATION"));
	}

	@Test
	@DisplayName("다시 보낸 요청은 저장할 때의 postMealAlarmAt을 돌려준다 (그사이 식후 알림 시간을 바꿔도)")
	void storedAlarmAt() throws Exception {
		var access = users.consented();
		var key = UUID.randomUUID();
		postMeal(access, body(key, "김밥", null, null, null)).andExpect(status().isCreated());
		mockMvc.perform(patch("/users/me/profile").header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"postMealAlarmMinutes\": 90}")).andExpect(status().isOk());

		postMeal(access, body(key, "김밥", null, null, null)).andExpect(status().isOk())
			.andExpect(jsonPath("$.postMealAlarmAt").value(ALARM_AT));
	}

	@Test
	@DisplayName("다시 보낸 요청은 MealRecorded · PostMealAlarmChanged를 또 발행하지 않는다")
	void noDuplicateEvents() throws Exception {
		var access = users.consented();
		var key = UUID.randomUUID();
		postMeal(access, body(key, "김밥", null, null, null)).andExpect(status().isCreated());

		postMeal(access, body(key, "김밥", null, null, null)).andExpect(status().isOk());

		assertThat(events.stream(MealRecorded.class)).hasSize(1);
		assertThat(events.stream(PostMealAlarmChanged.class)).hasSize(1);
	}

	@Test
	@DisplayName("같은 키 + 메뉴가 다르면 409 IDEMPOTENCY_KEY_CONFLICT이고 기존 기록은 그대로다")
	void differentMenu() throws Exception {
		var access = users.consented();
		var key = UUID.randomUUID();
		postMeal(access, body(key, "김밥", null, null, null)).andExpect(status().isCreated());

		postMeal(access, body(key, "라면", null, null, null)).andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_CONFLICT"));

		assertThat(jdbc.queryForObject("select menu_text from meal_records where client_request_id = ?", String.class,
				key)).isEqualTo("김밥");
	}

	@Test
	@DisplayName("같은 키 + 탄수화물 레벨만 달라도 409")
	void differentCarbs() throws Exception {
		var access = users.consented();
		var key = UUID.randomUUID();
		postMeal(access, body(key, null, "LOW", "NOTIFICATION", null)).andExpect(status().isCreated());

		postMeal(access, body(key, null, "HIGH", "NOTIFICATION", null)).andExpect(status().isConflict());
	}

	@Test
	@DisplayName("같은 키 + 기기 입력 시각(recordedAt)이 다르면 409")
	void differentRecordedAt() throws Exception {
		var access = users.consented();
		var key = UUID.randomUUID();
		postMeal(access, body(key, "김밥", null, null, "2026-12-16T08:31:00+09:00")).andExpect(status().isCreated());

		postMeal(access, body(key, "김밥", null, null, "2026-12-16T08:40:00+09:00")).andExpect(status().isConflict());
	}

	@Test
	@DisplayName("409 응답과 로그에 메뉴가 남지 않는다")
	void conflictHasNoMenu(CapturedOutput output) throws Exception {
		var access = users.consented();
		var key = UUID.randomUUID();
		postMeal(access, body(key, "김밥", null, null, null)).andExpect(status().isCreated());
		int start = output.getAll().length();

		var response = postMeal(access, body(key, "비밀메뉴-R8W", null, null, null)).andExpect(status().isConflict())
			.andReturn()
			.getResponse()
			.getContentAsString();

		assertThat(response).doesNotContain("비밀메뉴-R8W").doesNotContain("김밥");
		assertThat(output.getAll().substring(start)).doesNotContain("비밀메뉴-R8W").doesNotContain("김밥");
	}

	@Test
	@DisplayName("다른 사용자가 같은 키를 쓰면 별개 기록으로 저장한다 (201)")
	void otherUserSameKey() throws Exception {
		var key = UUID.randomUUID();
		var first = idOf(postMeal(users.consented(), body(key, "김밥", null, null, null))
			.andExpect(status().isCreated()));

		var second = idOf(postMeal(users.consented(), body(key, "김밥", null, null, null))
			.andExpect(status().isCreated()));

		assertThat(second).isNotEqualTo(first);
		assertThat(countByKey(key)).isEqualTo(2);
	}

	@Test
	@DisplayName("같은 요청을 동시에 10번 보내도 1건만 저장되고, 201은 하나 · 나머지는 200이며 이벤트도 한 번씩만 나간다")
	void concurrentRetries() throws Exception {
		var access = users.consented();
		var key = UUID.randomUUID();
		var json = body(key, "김밥", null, null, null);
		var ready = new CountDownLatch(1);
		var responses = new ArrayList<Future<MockHttpServletResponse>>();

		try (var executor = Executors.newFixedThreadPool(10)) {
			for (int i = 0; i < 10; i++) {
				responses.add(executor.submit(() -> {
					ready.await();
					return postMeal(access, json).andReturn().getResponse();
				}));
			}
			ready.countDown();
		}

		var statuses = new ArrayList<Integer>();
		var ids = new ArrayList<Long>();
		for (var future : responses) {
			var response = future.get();
			statuses.add(response.getStatus());
			ids.add(((Number) JsonPath.read(response.getContentAsString(), "$.id")).longValue());
		}
		assertThat(statuses).containsOnly(201, 200).filteredOn(s -> s == 201).hasSize(1);
		assertThat(ids).containsOnly(ids.getFirst());
		assertThat(countByKey(key)).isEqualTo(1);
		assertThat(events.stream(MealRecorded.class)).hasSize(1);
		assertThat(events.stream(PostMealAlarmChanged.class)).hasSize(1);
	}

	static String body(UUID key, String menu, String carbsLevel, String source, String recordedAt) {
		return "{\"clientRequestId\": \"" + key + "\", \"mealType\": \"LUNCH\", \"eatenAt\": \"" + EATEN_AT + "\""
				+ (menu == null ? "" : ", \"menuText\": \"" + menu + "\"")
				+ (carbsLevel == null ? "" : ", \"carbsLevel\": \"" + carbsLevel + "\"")
				+ (source == null ? "" : ", \"source\": \"" + source + "\"")
				+ (recordedAt == null ? "" : ", \"recordedAt\": \"" + recordedAt + "\"") + "}";
	}

	ResultActions postMeal(String access, String json) throws Exception {
		return mockMvc.perform(post("/meal-records").header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
			.contentType(MediaType.APPLICATION_JSON)
			.content(json));
	}

	static long idOf(ResultActions result) throws Exception {
		return ((Number) JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
	}

	int countByKey(UUID key) {
		return jdbc.queryForObject("select count(*) from meal_records where client_request_id = ?", Integer.class,
				key);
	}

}
