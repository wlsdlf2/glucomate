package com.glucomate.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import com.glucomate.notification.application.NotificationDispatcher;
import com.glucomate.notification.domain.AlarmType;
import com.glucomate.notification.domain.PushMessage;
import com.glucomate.notification.push.FakePushSender;
import com.glucomate.support.IntegrationTest;
import com.glucomate.support.TestClock;
import com.glucomate.support.TestUsers;
import com.jayway.jsonpath.JsonPath;

@IntegrationTest
@AutoConfigureMockMvc
class NotificationApiIntegrationTest {

	static final Instant NOW = Instant.parse("2026-12-16T03:00:00Z");

	@Autowired
	MockMvc mockMvc;

	@Autowired
	TestClock clock;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	NotificationDispatcher dispatcher;

	@Autowired
	FakePushSender pushes;

	String access;

	long userId;

	@BeforeEach
	void setUp() throws Exception {
		clock.setInstant(NOW);
		access = new TestUsers(mockMvc).consented("fake-" + UUID.randomUUID());
		userId = userIdOf(access);
	}

	static String token(String platform, String token) {
		return """
				{"platform":"%s","token":"%s"}""".formatted(platform, token);
	}

	@Nested
	@DisplayName("기기 토큰")
	class Tokens {

		@Test
		@DisplayName("등록하면 204, 같은 토큰을 다시 등록해도 한 줄")
		void register() throws Exception {
			var t = "tok-" + UUID.randomUUID();
			perform(post("/device-tokens", token("ANDROID", t))).andExpect(status().isNoContent());
			perform(post("/device-tokens", token("ANDROID", t))).andExpect(status().isNoContent());

			assertThat(jdbc.queryForObject("select count(*) from device_tokens where token = ?", Integer.class, t))
				.isEqualTo(1);
		}

		@Test
		@DisplayName("다른 계정이 같은 토큰을 등록하면 주인이 바뀐다 (한 기기에 한 계정)")
		void reassigned() throws Exception {
			var t = "tok-" + UUID.randomUUID();
			perform(post("/device-tokens", token("IOS", t)));
			access = new TestUsers(mockMvc).consented("fake-" + UUID.randomUUID());
			long other = userIdOf(access);

			perform(post("/device-tokens", token("IOS", t))).andExpect(status().isNoContent());

			assertThat(jdbc.queryForObject("select user_id from device_tokens where token = ?", Long.class, t))
				.isEqualTo(other);
		}

		@Test
		@DisplayName("같은 토큰을 동시에 등록해도 모두 204이고 한 줄")
		void concurrent() throws Exception {
			var t = "tok-" + UUID.randomUUID();
			var pool = java.util.concurrent.Executors.newFixedThreadPool(4);
			try {
				var start = new java.util.concurrent.CountDownLatch(1);
				var futures = new java.util.ArrayList<java.util.concurrent.Future<Integer>>();
				for (int i = 0; i < 4; i++) {
					futures.add(pool.submit(() -> {
						start.await();
						return perform(post("/device-tokens", token("ANDROID", t))).andReturn().getResponse().getStatus();
					}));
				}
				start.countDown();
				for (var f : futures) {
					assertThat(f.get()).isEqualTo(204);
				}
			}
			finally {
				pool.shutdown();
			}
			assertThat(jdbc.queryForObject("select count(*) from device_tokens where token = ?", Integer.class, t))
				.isEqualTo(1);
		}

		@Test
		@DisplayName("토큰 형식이 틀리면 400 DEVICE_TOKEN_INVALID")
		void invalid() throws Exception {
			perform(post("/device-tokens", token("ANDROID", "has space"))).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("DEVICE_TOKEN_INVALID"));
			perform(post("/device-tokens", token("ANDROID", ""))).andExpect(status().isBadRequest());
		}

		@Test
		@DisplayName("지우면 204, 내 토큰이 아니면 404")
		void delete() throws Exception {
			var t = "tok-" + UUID.randomUUID();
			perform(post("/device-tokens", token("ANDROID", t)));
			var mine = access;
			access = new TestUsers(mockMvc).consented("fake-" + UUID.randomUUID());
			perform(deleteToken(t)).andExpect(status().isNotFound());

			access = mine;
			perform(deleteToken(t)).andExpect(status().isNoContent());
			assertThat(jdbc.queryForObject("select count(*) from device_tokens where token = ?", Integer.class, t))
				.isZero();
		}

	}

	@Nested
	@DisplayName("발송")
	class Dispatch {

		@Test
		@DisplayName("보내면 알림 기록(SENT)을 남기고 사용자의 모든 기기로 같은 알림 id를 보낸다")
		void send() throws Exception {
			var a = "tok-" + UUID.randomUUID();
			var b = "tok-" + UUID.randomUUID();
			perform(post("/device-tokens", token("ANDROID", a)));
			perform(post("/device-tokens", token("IOS", b)));

			long id = dispatcher.send(userId, PushMessage.of(AlarmType.FASTING, "공복 혈당", "아침 공복 혈당을 적어 볼까요?"),
					NOW);

			assertThat(jdbc.queryForMap("select * from notification_logs where id = ?", id))
				.containsEntry("type", "FASTING")
				.containsEntry("status", "SENT");
			assertThat(pushes.sentTo(a)).singleElement()
				.satisfies(m -> assertThat(m.data()).containsEntry("notificationId", String.valueOf(id))
					.containsEntry("type", "FASTING"));
			assertThat(pushes.sentTo(b)).hasSize(1);
		}

		@Test
		@DisplayName("기기가 없으면 NO_DEVICE, 모든 기기에서 실패하면 FAILED로 남긴다 (하루 상한에 세지 않게)")
		void notDelivered() throws Exception {
			long none = dispatcher.send(userId, PushMessage.of(AlarmType.FASTING, "공복 혈당", "아침 공복 혈당을 적어 볼까요?"),
					NOW);
			perform(post("/device-tokens", token("ANDROID", FakePushSender.FAILING_PREFIX + UUID.randomUUID())));
			long failed = dispatcher.send(userId, PushMessage.of(AlarmType.FASTING, "공복 혈당", "아침 공복 혈당을 적어 볼까요?"),
					NOW);

			assertThat(jdbc.queryForObject("select status from notification_logs where id = ?", String.class, none))
				.isEqualTo("NO_DEVICE");
			assertThat(jdbc.queryForObject("select status from notification_logs where id = ?", String.class, failed))
				.isEqualTo("FAILED");
		}

		@Test
		@DisplayName("발송 중 예상 밖 예외가 나도 기록을 FAILED로 마무리하고, 다른 기기에는 보낸다")
		void unexpected() throws Exception {
			var ok = "tok-" + UUID.randomUUID();
			perform(post("/device-tokens", token("ANDROID", FakePushSender.THROWING_PREFIX + UUID.randomUUID())));
			long failed = dispatcher.send(userId, PushMessage.of(AlarmType.FASTING, "공복 혈당", "아침 공복 혈당을 적어 볼까요?"),
					NOW);
			perform(post("/device-tokens", token("IOS", ok)));
			long sent = dispatcher.send(userId, PushMessage.of(AlarmType.MEAL_CHECK, "저녁 드셨어요?", "탄수화물 양만 골라도 기록돼요"),
					NOW);

			assertThat(jdbc.queryForObject("select status from notification_logs where id = ?", String.class, failed))
				.isEqualTo("FAILED");
			assertThat(jdbc.queryForObject("select status from notification_logs where id = ?", String.class, sent))
				.isEqualTo("SENT");
			assertThat(pushes.sentTo(ok)).hasSize(1);
		}

		@Test
		@DisplayName("같은 알림 키로 다시 보내면 보내지 않고 처음 기록 id를 돌려준다")
		void dedup() throws Exception {
			var a = "tok-" + UUID.randomUUID();
			perform(post("/device-tokens", token("ANDROID", a)));
			var message = PushMessage.of(AlarmType.FASTING, "공복 혈당", "아침 공복 혈당을 적어 볼까요?")
				.with("dedupKey", "FASTING:2026-12-16");

			long first = dispatcher.send(userId, message, NOW);
			long second = dispatcher.send(userId, message, NOW);

			assertThat(second).isEqualTo(first);
			assertThat(pushes.sentTo(a)).hasSize(1);
		}

		@Test
		@DisplayName("FCM이 모르는 토큰이라고 하면 그 토큰을 지운다")
		void unregistered() throws Exception {
			var dead = FakePushSender.UNREGISTERED_PREFIX + UUID.randomUUID();
			perform(post("/device-tokens", token("ANDROID", dead)));

			dispatcher.send(userId, PushMessage.of(AlarmType.FASTING, "공복 혈당", "아침 공복 혈당을 적어 볼까요?"), NOW);

			assertThat(jdbc.queryForObject("select count(*) from device_tokens where token = ?", Integer.class, dead))
				.isZero();
		}

	}

	@Nested
	@DisplayName("응답")
	class Responses {

		@Test
		@DisplayName("첫 응답만 남기고, 남의 알림은 404, 모르는 응답은 400")
		void respond() throws Exception {
			long id = dispatcher.send(userId, PushMessage.of(AlarmType.MEAL_CHECK, "저녁 드셨어요?", "탄수화물 양만 골라도 기록돼요"),
					NOW);

			perform(post("/notifications/" + id + "/responses", "{\"response\":\"ACTION_MEDIUM\"}"))
				.andExpect(status().isNoContent());
			perform(post("/notifications/" + id + "/responses", "{\"response\":\"OPENED\"}"))
				.andExpect(status().isNoContent());
			perform(post("/notifications/" + id + "/responses", "{\"response\":\"WHATEVER\"}"))
				.andExpect(status().isBadRequest());

			assertThat(jdbc.queryForObject("select response from notification_logs where id = ?", String.class, id))
				.isEqualTo("ACTION_MEDIUM");
			access = new TestUsers(mockMvc).consented("fake-" + UUID.randomUUID());
			perform(post("/notifications/" + id + "/responses", "{\"response\":\"OPENED\"}"))
				.andExpect(status().isNotFound());
		}

	}

	ResultActions perform(MockHttpServletRequestBuilder request) throws Exception {
		return mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + access));
	}

	/** 토큰은 경로가 아니라 본문으로 (접근 로그에 남지 않게) */
	static MockHttpServletRequestBuilder deleteToken(String token) {
		return MockMvcRequestBuilders.delete("/device-tokens")
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"token\":\"" + token + "\"}");
	}

	static MockHttpServletRequestBuilder post(String path, String json) {
		return MockMvcRequestBuilders.post(path).contentType(MediaType.APPLICATION_JSON).content(json);
	}

	long userIdOf(String token) throws Exception {
		var body = mockMvc
			.perform(MockMvcRequestBuilders.get("/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
			.andReturn()
			.getResponse()
			.getContentAsString();
		return ((Number) JsonPath.read(body, "$.id")).longValue();
	}

}
