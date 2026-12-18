package com.glucomate.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicLong;

import org.awaitility.Awaitility;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.modulith.test.EnableScenarios;
import org.springframework.modulith.test.Scenario;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import com.glucomate.record.PostMealAlarmChanged;
import com.glucomate.support.IntegrationTest;
import com.glucomate.support.TestClock;
import com.glucomate.support.TestUsers;
import com.jayway.jsonpath.JsonPath;

/**
 * 식후 측정 알림 예약 (14번). record의 기록 API를 부르면 record가 보낸 PostMealAlarmChanged를 notification이 비동기로
 * 받아 post_meal_alarm_schedules에 식사별 예약 상태를 저장한다. 시각은 서울 기준, 지금은 2026-12-16 09:00, 식후 알림
 * 시간은 기본 120분.
 */
@IntegrationTest
@AutoConfigureMockMvc
@EnableScenarios
@DisplayName("식후 측정 알림 예약")
class PostMealAlarmScheduleIntegrationTest {

	/** 서울 2026-12-16 09:00 */
	static final Instant NOW = Instant.parse("2026-12-16T00:00:00Z");

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	TestClock clock;

	String access;

	@BeforeEach
	void setUp() throws Exception {
		clock.setInstant(NOW);
		access = new TestUsers(mockMvc).consented();
	}

	@Nested
	@DisplayName("식사")
	class Meals {

		@Test
		@DisplayName("식사를 기록하면 식사 시각 + 120분으로 예약된다 (순번 1)")
		void created(Scenario scenario) {
			var meal = new AtomicLong();

			scenario.stimulate(() -> meal.set(call(() -> meal("BREAKFAST", at("08:30")))))
				.andWaitForStateChange(() -> scheduleAt(meal.get(), 1))
				.andVerify(schedule -> assertThat(alarmAt(schedule)).isEqualTo(at("10:30").toInstant()));
		}

		@Test
		@DisplayName("식사 시각을 고치면 고친 시각 + 120분으로 다시 예약된다 (순번 2)")
		void eatenAtChanged(Scenario scenario) {
			long meal = mealScheduled("BREAKFAST", at("08:30"));

			scenario.stimulate(() -> call(() -> updateMeal(meal, "BREAKFAST", at("08:45"))))
				.andWaitForStateChange(() -> scheduleAt(meal, 2))
				.andVerify(schedule -> assertThat(alarmAt(schedule)).isEqualTo(at("10:45").toInstant()));
		}

		@Test
		@DisplayName("식사를 지우면 예약이 취소되고, 식사별 행(마지막 순번)은 남는다")
		void deleted(Scenario scenario) {
			long meal = mealScheduled("BREAKFAST", at("08:30"));

			scenario.stimulate(() -> call(() -> delete("meal-records", meal)))
				.andWaitForStateChange(() -> scheduleAt(meal, 2))
				.andVerify(schedule -> assertThat(alarmAt(schedule)).isNull());
		}

		@Test
		@DisplayName("알림 시각이 이미 지난 식사는 record가 이벤트를 보내지 않아 예약 행이 없다")
		void alreadyPassed() {
			long meal = call(() -> meal("BREAKFAST", at("06:00")));

			assertThat(publicationsOf(meal)).isZero();
			assertThat(scheduleOf(meal)).isEmpty();
		}

	}

	@Nested
	@DisplayName("짝")
	class Pairs {

		@Test
		@DisplayName("식후 혈당을 기록해 짝이 생기면 예약이 취소된다")
		void pairedByGlucose(Scenario scenario) {
			long meal = mealScheduled("BREAKFAST", at("07:20"));

			scenario.stimulate(() -> call(() -> glucose(160, at("08:55"), "AFTER_MEAL")))
				.andWaitForStateChange(() -> scheduleAt(meal, 2))
				.andVerify(schedule -> assertThat(alarmAt(schedule)).isNull());
		}

		@Test
		@DisplayName("식사 시각을 고쳐 짝이 생기면 취소되고, 다시 고쳐 짝이 풀리면 다시 예약된다")
		void pairedAndUnpairedByEatenAt(Scenario scenario) {
			call(() -> glucose(160, at("08:55"), "AFTER_MEAL"));
			long meal = mealScheduled("BREAKFAST", at("08:30"));

			scenario.stimulate(() -> call(() -> updateMeal(meal, "BREAKFAST", at("07:20"))))
				.andWaitForStateChange(() -> scheduleAt(meal, 2))
				.andVerify(schedule -> assertThat(alarmAt(schedule)).isNull());
			scenario.stimulate(() -> call(() -> updateMeal(meal, "BREAKFAST", at("08:30"))))
				.andWaitForStateChange(() -> scheduleAt(meal, 3))
				.andVerify(schedule -> assertThat(alarmAt(schedule)).isEqualTo(at("10:30").toInstant()));
		}

		@Test
		@DisplayName("짝인 식후 혈당을 지우면 짝이 풀려 다시 예약된다")
		void unpairedByGlucoseDeletion(Scenario scenario) {
			long meal = mealScheduled("BREAKFAST", at("07:20"));
			long glucose = call(() -> glucose(160, at("08:55"), "AFTER_MEAL"));
			awaitSchedule(meal, 2);

			scenario.stimulate(() -> call(() -> delete("glucose-records", glucose)))
				.andWaitForStateChange(() -> scheduleAt(meal, 3))
				.andVerify(schedule -> assertThat(alarmAt(schedule)).isEqualTo(at("09:20").toInstant()));
		}

	}

	@Nested
	@DisplayName("늦게 · 거꾸로 도착한 이벤트")
	class OutOfOrder {

		@Test
		@DisplayName("취소 뒤에 옛 예약 이벤트가 도착해도 알림이 되살아나지 않는다")
		void staleScheduleAfterCancel(Scenario scenario) {
			long meal = mealScheduled("BREAKFAST", at("08:30"));
			scenario.stimulate(() -> call(() -> delete("meal-records", meal))).andWaitForStateChange(() -> scheduleAt(meal, 2));

			scenario.publish(new PostMealAlarmChanged(meal, userId(), at("10:30").toInstant(), 1))
				.andWaitForStateChange(() -> processedOrNull(meal, 1))
				.andVerify(processed -> {
					var schedule = scheduleOf(meal).orElseThrow();
					assertThat(alarmAt(schedule)).isNull();
					assertThat(sequence(schedule)).isEqualTo(2);
				});
		}

		@Test
		@DisplayName("순번 3이 먼저, 순번 2가 나중에 도착하면 순번 3의 상태가 남는다")
		void newerFirst(Scenario scenario) {
			long meal = unknownMealId();
			long user = userId();

			scenario.publish(new PostMealAlarmChanged(meal, user, at("11:00").toInstant(), 3))
				.andWaitForStateChange(() -> scheduleAt(meal, 3));
			scenario.publish(new PostMealAlarmChanged(meal, user, at("10:30").toInstant(), 2))
				.andWaitForStateChange(() -> processedOrNull(meal, 2))
				.andVerify(processed -> {
					var schedule = scheduleOf(meal).orElseThrow();
					assertThat(alarmAt(schedule)).isEqualTo(at("11:00").toInstant());
					assertThat(sequence(schedule)).isEqualTo(3);
				});
		}

		@Test
		@DisplayName("처음 도착한 이벤트가 취소(순번 2)여도 행이 남아, 나중에 온 순번 1 예약은 무시된다")
		void cancelFirst(Scenario scenario) {
			long meal = unknownMealId();
			long user = userId();

			scenario.publish(new PostMealAlarmChanged(meal, user, null, 2))
				.andWaitForStateChange(() -> scheduleAt(meal, 2));
			scenario.publish(new PostMealAlarmChanged(meal, user, at("10:30").toInstant(), 1))
				.andWaitForStateChange(() -> processedOrNull(meal, 1))
				.andVerify(processed -> assertThat(alarmAt(scheduleOf(meal).orElseThrow())).isNull());
		}

		@Test
		@DisplayName("같은 식사의 이벤트 두 개를 한 번에 보내도 순번이 큰 쪽이 남는다")
		void sameMealAtOnce(Scenario scenario) {
			long meal = unknownMealId();
			long user = userId();

			// 리스너는 커밋 뒤에 돌므로 두 이벤트를 한 트랜잭션에서 보낸다
			scenario.stimulate((tx, events) -> {
				tx.executeWithoutResult(status -> {
					events.publishEvent(new PostMealAlarmChanged(meal, user, null, 2));
					events.publishEvent(new PostMealAlarmChanged(meal, user, at("10:30").toInstant(), 1));
				});
			})
				.andWaitForStateChange(() -> processed(meal, 1) && processed(meal, 2) ? Boolean.TRUE : null)
				.andVerify(processed -> {
					var schedule = scheduleOf(meal).orElseThrow();
					assertThat(alarmAt(schedule)).isNull();
					assertThat(sequence(schedule)).isEqualTo(2);
				});
		}

	}

	// ---- 도우미 ----

	static OffsetDateTime at(String seoulTime) {
		return OffsetDateTime.parse("2026-12-16T" + seoulTime + ":00+09:00");
	}

	/** 식사를 기록하고 순번 1 예약이 저장될 때까지 기다린다 */
	long mealScheduled(String mealType, OffsetDateTime eatenAt) {
		long meal = call(() -> meal(mealType, eatenAt));
		awaitSchedule(meal, 1);
		return meal;
	}

	void awaitSchedule(long mealId, long sequence) {
		Awaitility.await().atMost(Duration.ofSeconds(10)).until(() -> scheduleAt(mealId, sequence) != null);
	}

	long meal(String mealType, OffsetDateTime eatenAt) throws Exception {
		var json = "{\"clientRequestId\": \"" + UUID.randomUUID() + "\", \"mealType\": \"" + mealType
				+ "\", \"eatenAt\": \"" + eatenAt + "\"}";
		return idOf(send(MockMvcRequestBuilders.post("/meal-records"), json).andExpect(status().isCreated()));
	}

	long glucose(int value, OffsetDateTime measuredAt, String context) throws Exception {
		var json = "{\"clientRequestId\": \"" + UUID.randomUUID() + "\", \"valueMgDl\": " + value
				+ ", \"measuredAt\": \"" + measuredAt + "\", \"context\": \"" + context + "\"}";
		return idOf(send(MockMvcRequestBuilders.post("/glucose-records"), json).andExpect(status().isCreated()));
	}

	long updateMeal(long id, String mealType, OffsetDateTime eatenAt) throws Exception {
		long version = jdbc.queryForObject("select version from meal_records where id = ?", Long.class, id);
		var json = "{\"version\": " + version + ", \"mealType\": \"" + mealType + "\", \"eatenAt\": \"" + eatenAt
				+ "\"}";
		send(MockMvcRequestBuilders.patch("/meal-records/" + id), json).andExpect(status().isOk());
		return id;
	}

	long delete(String path, long id) throws Exception {
		mockMvc
			.perform(MockMvcRequestBuilders.delete("/" + path + "/" + id)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + access))
			.andExpect(status().isNoContent());
		return id;
	}

	ResultActions send(MockHttpServletRequestBuilder request, String json) throws Exception {
		return mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
			.contentType(MediaType.APPLICATION_JSON)
			.content(json));
	}

	static long idOf(ResultActions result) throws Exception {
		return ((Number) JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
	}

	static <T> T call(Callable<T> action) {
		try {
			return action.call();
		}
		catch (Exception e) {
			throw new IllegalStateException(e);
		}
	}

	/** 이 테스트 사용자의 ID (식사를 하나 기록해 그 식사의 user_id로) */
	long userId() {
		long meal = call(() -> meal("SNACK", at("06:00")));
		return jdbc.queryForObject("select user_id from meal_records where id = ?", Long.class, meal);
	}

	/** meal_records에 없는 식사 ID. 예약 행은 식사를 참조하지 않으므로 이벤트만으로 순서를 재현한다 */
	long unknownMealId() {
		return 1_000_000_000L + Math.abs(UUID.randomUUID().getLeastSignificantBits() % 1_000_000_000L);
	}

	Optional<Map<String, Object>> scheduleOf(long mealId) {
		return jdbc.queryForList("select * from post_meal_alarm_schedules where meal_record_id = ?", mealId)
			.stream()
			.findFirst();
	}

	/** 순번이 sequence가 된 예약. 아니면 null (Scenario가 다시 기다림) */
	Map<String, Object> scheduleAt(long mealId, long sequence) {
		return scheduleOf(mealId).filter(schedule -> sequence(schedule) == sequence).orElse(null);
	}

	/** 이 식사 · 순번의 PostMealAlarmChanged 처리가 끝났는지 (무시된 이벤트는 행이 바뀌지 않아 처리 기록으로 확인) */
	boolean processed(long mealId, long sequence) {
		return jdbc.queryForObject("""
				select count(*) from event_publication
				where event_type like '%PostMealAlarmChanged' and completion_date is not null
				and serialized_event like ? and serialized_event like ?""", Long.class,
				"%\"mealRecordId\":" + mealId + ",%", "%\"sequence\":" + sequence + "}%") > 0;
	}

	/** 처리가 끝났으면 true, 아니면 null (Scenario가 다시 기다림) */
	Boolean processedOrNull(long mealId, long sequence) {
		return processed(mealId, sequence) ? Boolean.TRUE : null;
	}

	long publicationsOf(long mealId) {
		return jdbc.queryForObject("""
				select count(*) from event_publication
				where event_type like '%PostMealAlarmChanged' and serialized_event like ?""", Long.class,
				"%\"mealRecordId\":" + mealId + ",%");
	}

	static Instant alarmAt(Map<String, Object> schedule) {
		var value = schedule.get("alarm_at");
		return value == null ? null : ((java.sql.Timestamp) value).toInstant();
	}

	static long sequence(Map<String, Object> schedule) {
		return ((Number) schedule.get("sequence")).longValue();
	}

}
