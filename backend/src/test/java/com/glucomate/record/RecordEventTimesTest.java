package com.glucomate.record;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import com.glucomate.support.IntegrationTest;
import com.glucomate.support.TestClock;
import com.glucomate.support.TestUsers;

/** 보상(몰아 적기 · 기기 시계 판정)이 쓰는 시각을 record 이벤트가 담는지 */
@IntegrationTest
@AutoConfigureMockMvc
@RecordApplicationEvents
@DisplayName("기록 이벤트의 입력 시각 · 받은 시각")
class RecordEventTimesTest {

	static final Instant NOW = Instant.parse("2026-12-16T00:00:00Z");

	@Autowired
	MockMvc mockMvc;

	@Autowired
	TestClock clock;

	@Autowired
	ApplicationEvents events;

	String access;

	@BeforeEach
	void setUp() throws Exception {
		clock.setInstant(NOW);
		access = new TestUsers(mockMvc).consented();
	}

	@Test
	@DisplayName("혈당 기록 이벤트는 기기 입력 시각과 서버가 받은 시각을 담는다")
	void glucose() throws Exception {
		post("/glucose-records", """
				{"clientRequestId": "%s", "valueMgDl": 110, "measuredAt": "2026-12-15T23:30:00Z",
				 "context": "FASTING", "recordedAt": "2026-12-15T23:40:00Z"}""".formatted(UUID.randomUUID()));

		var event = events.stream(GlucoseRecorded.class).findFirst().orElseThrow();
		assertThat(event.recordedAt()).isEqualTo(Instant.parse("2026-12-15T23:40:00Z"));
		assertThat(event.receivedAt()).isEqualTo(NOW);
	}

	@Test
	@DisplayName("식사 기록 이벤트는 기기 입력 시각과 서버가 받은 시각을 담는다")
	void meal() throws Exception {
		post("/meal-records", """
				{"clientRequestId": "%s", "mealType": "LUNCH", "eatenAt": "2026-12-15T23:00:00Z",
				 "recordedAt": "2026-12-15T23:10:00Z"}""".formatted(UUID.randomUUID()));

		var event = events.stream(MealRecorded.class).findFirst().orElseThrow();
		assertThat(event.recordedAt()).isEqualTo(Instant.parse("2026-12-15T23:10:00Z"));
		assertThat(event.receivedAt()).isEqualTo(NOW);
	}

	@Test
	@DisplayName("운동 기록 이벤트는 기기 입력 시각과 서버가 받은 시각을 담는다")
	void exercise() throws Exception {
		post("/exercise-records", """
				{"clientRequestId": "%s", "kind": "WALK", "startedAt": "2026-12-15T22:00:00Z", "durationMin": 20,
				 "intensity": "LIGHT", "recordedAt": "2026-12-15T22:30:00Z"}""".formatted(UUID.randomUUID()));

		var event = events.stream(ExerciseRecorded.class).findFirst().orElseThrow();
		assertThat(event.recordedAt()).isEqualTo(Instant.parse("2026-12-15T22:30:00Z"));
		assertThat(event.receivedAt()).isEqualTo(NOW);
	}

	@Test
	@DisplayName("입력 시각을 보내지 않으면 서버가 받은 시각이 입력 시각이다")
	void recordedAtDefaultsToReceived() throws Exception {
		post("/glucose-records", """
				{"clientRequestId": "%s", "valueMgDl": 110, "measuredAt": "2026-12-15T23:30:00Z",
				 "context": "FASTING"}""".formatted(UUID.randomUUID()));

		var event = events.stream(GlucoseRecorded.class).findFirst().orElseThrow();
		assertThat(event.recordedAt()).isEqualTo(NOW);
	}

	@Test
	@DisplayName("짝 이벤트는 식후 측정 시각 · 식사와 식후 값 중 늦은 입력 시각 · 받은 시각을 담는다")
	void pair() throws Exception {
		post("/meal-records", """
				{"clientRequestId": "%s", "mealType": "BREAKFAST", "eatenAt": "2026-12-15T22:00:00Z",
				 "recordedAt": "2026-12-15T22:05:00Z"}""".formatted(UUID.randomUUID()));
		post("/glucose-records", """
				{"clientRequestId": "%s", "valueMgDl": 150, "measuredAt": "2026-12-15T23:50:00Z",
				 "context": "AFTER_MEAL", "recordedAt": "2026-12-15T23:55:00Z"}""".formatted(UUID.randomUUID()));

		var event = events.stream(MealPaired.class).findFirst().orElseThrow();
		assertThat(event.completedAt()).isEqualTo(Instant.parse("2026-12-15T23:50:00Z"));
		assertThat(event.recordedAt()).isEqualTo(Instant.parse("2026-12-15T23:55:00Z"));
		assertThat(event.receivedAt()).isEqualTo(NOW);
	}

	void post(String path, String json) throws Exception {
		mockMvc
			.perform(MockMvcRequestBuilders.post(path)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
				.contentType(MediaType.APPLICATION_JSON)
				.content(json))
			.andExpect(status().isCreated());
	}

}
