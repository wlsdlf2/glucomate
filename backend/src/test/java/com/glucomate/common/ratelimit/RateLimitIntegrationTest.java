package com.glucomate.common.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.glucomate.support.IntegrationTest;
import com.glucomate.support.TestClock;
import com.glucomate.support.TestUsers;

/** 다른 테스트는 한도를 크게 둔다(application-test.yml). 여기서만 작게 */
@IntegrationTest
@AutoConfigureMockMvc
@TestPropertySource(properties = { "glucomate.rate-limit.rules.login.limit=2",
		"glucomate.rate-limit.rules.token-refresh.limit=2", "glucomate.rate-limit.rules.record-write.limit=2" })
@DisplayName("요청 횟수 제한")
class RateLimitIntegrationTest {

	@Autowired
	MockMvc mockMvc;

	@Autowired
	TestClock clock;

	static int hours;

	/** 횟수는 테스트끼리 이어지므로, 앞 테스트가 쓴 만큼 다시 차도록 매번 더 늦은 시각에서 시작한다 */
	@BeforeEach
	void later() {
		clock.advance(Duration.ofHours(++hours));
	}

	@Test
	@DisplayName("로그인은 IP마다 센다. 넘으면 429 RATE_LIMITED와 Retry-After, 기다리면 다시 된다")
	void login() throws Exception {
		login("198.51.100.1").andExpect(status().isOk());
		login("198.51.100.1").andExpect(status().isOk());

		login("198.51.100.1").andExpect(status().isTooManyRequests())
			.andExpect(header().string(HttpHeaders.RETRY_AFTER, "30"))
			.andExpect(jsonPath("$.code").value("RATE_LIMITED"));
		login("198.51.100.2").andExpect(status().isOk());

		clock.advance(Duration.ofSeconds(30));
		login("198.51.100.1").andExpect(status().isOk());
	}

	@Test
	@DisplayName("로그인은 유효한 토큰을 붙여 보내도 IP로 센다 (토큰을 바꿔 가며 한도를 피하지 못하게)")
	void loginWithTokenStillPerIp() throws Exception {
		var tokens = new String[] { new TestUsers(mockMvc).loggedIn(), new TestUsers(mockMvc).loggedIn() };
		for (int i = 0; i < 2; i++) {
			loginWith(tokens[i], "198.51.100.9").andExpect(status().isOk());
		}
		clock.advance(Duration.ofSeconds(1));

		loginWith(tokens[0], "198.51.100.9").andExpect(status().isTooManyRequests());
	}

	@Test
	@DisplayName("형식이 틀린 로그인 · 토큰 갱신도 센다")
	void refresh() throws Exception {
		for (int i = 0; i < 2; i++) {
			refresh("198.51.100.3").andExpect(status().isUnauthorized());
		}
		refresh("198.51.100.3").andExpect(status().isTooManyRequests());
	}

	@Test
	@DisplayName("기록 생성 · 복약 체크는 사용자마다 함께 센다. 조회는 세지 않는다")
	void records() throws Exception {
		var one = new TestUsers(mockMvc).consented();
		clock.advance(Duration.ofMinutes(1));
		var other = new TestUsers(mockMvc).consented();

		glucose(one).andExpect(status().isCreated());
		mockMvc.perform(put("/medication-logs").header(HttpHeaders.AUTHORIZATION, "Bearer " + one)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"scheduleId\":1,\"date\":\"2026-12-16\",\"status\":\"TAKEN\",\"source\":\"HOME\"}"))
			.andExpect(status().isNotFound());

		glucose(one).andExpect(status().isTooManyRequests()).andExpect(jsonPath("$.code").value("RATE_LIMITED"));
		glucose(other).andExpect(status().isCreated());
		for (int i = 0; i < 3; i++) {
			assertThat(mockMvc.perform(get("/wallet").header(HttpHeaders.AUTHORIZATION, "Bearer " + one))
				.andReturn().getResponse().getStatus()).isEqualTo(200);
		}
	}

	@Test
	@DisplayName("한도는 동의 확인보다 먼저 본다: 동의 전 사용자도 넘으면 403이 아니라 429 (넘친 요청이 DB를 보지 않게)")
	void beforeConsentCheck() throws Exception {
		var notConsented = new TestUsers(mockMvc).loggedIn();
		for (int i = 0; i < 2; i++) {
			glucose(notConsented).andExpect(status().isForbidden());
		}

		glucose(notConsented).andExpect(status().isTooManyRequests());
	}

	ResultActions login(String ip) throws Exception {
		return mockMvc.perform(post("/auth/kakao/login").with(r -> {
			r.setRemoteAddr(ip);
			return r;
		}).contentType(MediaType.APPLICATION_JSON).content("{\"socialToken\": \"fake-" + UUID.randomUUID() + "\"}"));
	}

	ResultActions loginWith(String token, String ip) throws Exception {
		return mockMvc.perform(post("/auth/kakao/login").with(r -> {
			r.setRemoteAddr(ip);
			return r;
		}).header(HttpHeaders.AUTHORIZATION, "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
			.content("{\"socialToken\": \"fake-" + UUID.randomUUID() + "\"}"));
	}

	ResultActions refresh(String ip) throws Exception {
		return mockMvc.perform(post("/auth/refresh").with(r -> {
			r.setRemoteAddr(ip);
			return r;
		}).contentType(MediaType.APPLICATION_JSON).content("{\"refreshToken\": \"nope\"}"));
	}

	ResultActions glucose(String token) throws Exception {
		return mockMvc.perform(post("/glucose-records").header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"clientRequestId\": \"" + UUID.randomUUID()
					+ "\", \"valueMgDl\": 100, \"measuredAt\": \"2026-12-15T21:00:00Z\", \"context\": \"FASTING\"}"));
	}

}
