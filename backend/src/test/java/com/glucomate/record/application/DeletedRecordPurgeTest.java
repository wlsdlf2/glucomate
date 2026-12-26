package com.glucomate.record.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;

import com.glucomate.support.IntegrationTest;
import com.glucomate.support.TestClock;
import com.glucomate.support.TestUsers;
import com.jayway.jsonpath.JsonPath;

@IntegrationTest
@AutoConfigureMockMvc
@DisplayName("지운 기록 완전 삭제")
class DeletedRecordPurgeTest {

	@Autowired
	MockMvc mockMvc;

	@Autowired
	DeletedRecordPurge purge;

	@Autowired
	JdbcClient jdbc;

	@Autowired
	TestClock clock;

	TestUsers users;

	@BeforeEach
	void setUpUsers() {
		users = new TestUsers(mockMvc);
	}

	@ParameterizedTest(name = "지운 지 {0} → 남는 행 {1}")
	@CsvSource({ "PT719H59M59S, 1", "PT720H, 0", "PT721H, 0" })
	@DisplayName("지운 혈당 · 식사 · 운동 기록은 지운 지 30일이 되면 서버에서 완전히 삭제된다")
	void purgesAfterThirtyDays(Duration elapsed, int remaining) throws Exception {
		var access = users.consented();
		long glucose = glucose(access, "2026-12-16T08:00:00+09:00", "FASTING");
		long meal = meal(access, "2026-12-16T08:30:00+09:00");
		long exercise = exercise(access, "2026-12-16T08:40:00+09:00");
		remove(access, "/glucose-records/" + glucose);
		remove(access, "/meal-records/" + meal);
		remove(access, "/exercise-records/" + exercise);

		clock.advance(elapsed);
		purge.run();

		assertThat(count("glucose_records", glucose)).isEqualTo(remaining);
		assertThat(count("meal_records", meal)).isEqualTo(remaining);
		assertThat(count("exercise_records", exercise)).isEqualTo(remaining);
	}

	@Test
	@DisplayName("지우지 않은 기록은 오래돼도 남는다")
	void keepsLiveRecords() throws Exception {
		var access = users.consented();
		long glucose = glucose(access, "2026-12-16T08:00:00+09:00", "FASTING");
		long meal = meal(access, "2026-12-16T08:30:00+09:00");
		long exercise = exercise(access, "2026-12-16T08:40:00+09:00");

		clock.advance(Duration.ofDays(400));
		purge.run();

		assertThat(count("glucose_records", glucose)).isOne();
		assertThat(count("meal_records", meal)).isOne();
		assertThat(count("exercise_records", exercise)).isOne();
	}

	@Test
	@DisplayName("지운 식후 혈당에 걸린 식사-혈당 짝이 있어도 삭제되고, 식사 기록은 남는다")
	void purgesPairedGlucose() throws Exception {
		var access = users.consented();
		long meal = meal(access, "2026-12-16T06:00:00+09:00");
		long after = glucose(access, "2026-12-16T08:00:00+09:00", "POST_MEAL");
		assertThat(pairs(meal)).isOne();
		remove(access, "/glucose-records/" + after);

		clock.advance(Duration.ofDays(30));
		purge.run();

		assertThat(count("glucose_records", after)).isZero();
		assertThat(count("meal_records", meal)).isOne();
		assertThat(pairs(meal)).isZero();
	}

	private long glucose(String access, String measuredAt, String context) throws Exception {
		return create(access, "/glucose-records", """
				{"clientRequestId": "%s", "valueMgDl": 110, "measuredAt": "%s", "context": "%s"}"""
			.formatted(UUID.randomUUID(), measuredAt, context));
	}

	private long meal(String access, String eatenAt) throws Exception {
		return create(access, "/meal-records", """
				{"clientRequestId": "%s", "mealType": "BREAKFAST", "eatenAt": "%s", "source": "MANUAL"}"""
			.formatted(UUID.randomUUID(), eatenAt));
	}

	private long exercise(String access, String startedAt) throws Exception {
		return create(access, "/exercise-records", """
				{"clientRequestId": "%s", "kind": "WALK", "startedAt": "%s", "durationMin": 20, "intensity": "LIGHT"}"""
			.formatted(UUID.randomUUID(), startedAt));
	}

	private long create(String access, String path, String body) throws Exception {
		var response = mockMvc
			.perform(post(path).header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
				.contentType(MediaType.APPLICATION_JSON)
				.content(body))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		return ((Number) JsonPath.read(response, "$.id")).longValue();
	}

	private void remove(String access, String path) throws Exception {
		mockMvc.perform(delete(path).header(HttpHeaders.AUTHORIZATION, "Bearer " + access))
			.andExpect(status().isNoContent());
	}

	private int count(String table, long id) {
		return jdbc.sql("select count(*) from " + table + " where id = :id").param("id", id).query(Integer.class).single();
	}

	private int pairs(long mealId) {
		return jdbc.sql("select count(*) from meal_glucose_pairs where meal_record_id = :id")
			.param("id", mealId)
			.query(Integer.class)
			.single();
	}

}
