package com.glucomate.record.web;

import static org.assertj.core.api.Assertions.assertThat;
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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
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
@DisplayName("운동 기록 멱등 (clientRequestId)")
class ExerciseRecordIdempotencyTest {

	static final String STARTED_AT = "2026-12-16T08:30:00+09:00";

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
	@DisplayName("같은 키 + 같은 내용을 다시 보내면 200이고 기존 기록을 돌려주며 ExerciseRecorded는 한 번만 나간다")
	void sameContent() throws Exception {
		var access = users.consented();
		var key = UUID.randomUUID();
		var first = idOf(postExercise(access, body(key, 30, "MODERATE")).andExpect(status().isCreated()));

		postExercise(access, body(key, 30, "MODERATE")).andExpect(status().isOk())
			.andExpect(jsonPath("$.id").value(first));

		assertThat(countByKey(key)).isEqualTo(1);
		assertThat(events.stream(ExerciseRecorded.class)).hasSize(1);
	}

	@Test
	@DisplayName("같은 키 + 운동 시간이 다르면 409 IDEMPOTENCY_KEY_CONFLICT")
	void differentDuration() throws Exception {
		var access = users.consented();
		var key = UUID.randomUUID();
		postExercise(access, body(key, 30, "MODERATE")).andExpect(status().isCreated());

		postExercise(access, body(key, 45, "MODERATE")).andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_CONFLICT"));
	}

	@Test
	@DisplayName("같은 키 + 강도만 달라도 409")
	void differentIntensity() throws Exception {
		var access = users.consented();
		var key = UUID.randomUUID();
		postExercise(access, body(key, 30, "MODERATE")).andExpect(status().isCreated());

		postExercise(access, body(key, 30, "HARD")).andExpect(status().isConflict());
	}

	@Test
	@DisplayName("같은 요청을 동시에 10번 보내도 1건만 저장되고, 201은 하나 · 나머지는 200이다")
	void concurrentRetries() throws Exception {
		var access = users.consented();
		var key = UUID.randomUUID();
		var json = body(key, 30, "MODERATE");
		var ready = new CountDownLatch(1);
		var responses = new ArrayList<Future<MockHttpServletResponse>>();

		try (var executor = Executors.newFixedThreadPool(10)) {
			for (int i = 0; i < 10; i++) {
				responses.add(executor.submit(() -> {
					ready.await();
					return postExercise(access, json).andReturn().getResponse();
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
		assertThat(events.stream(ExerciseRecorded.class)).hasSize(1);
	}

	static String body(UUID key, int durationMin, String intensity) {
		return "{\"clientRequestId\": \"" + key + "\", \"kind\": \"WALK\", \"startedAt\": \"" + STARTED_AT
				+ "\", \"durationMin\": " + durationMin + ", \"intensity\": \"" + intensity + "\"}";
	}

	ResultActions postExercise(String access, String json) throws Exception {
		return mockMvc.perform(post("/exercise-records").header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
			.contentType(MediaType.APPLICATION_JSON)
			.content(json));
	}

	static long idOf(ResultActions result) throws Exception {
		return ((Number) JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
	}

	int countByKey(UUID key) {
		return jdbc.queryForObject("select count(*) from exercise_records where client_request_id = ?",
				Integer.class, key);
	}

}
