package com.glucomate.common.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import com.glucomate.support.TestClockConfiguration;
import com.glucomate.support.TestcontainersConfiguration;

/** 프록시 뒤의 실제 IP는 톰캣이 바꾸므로 실제 포트로 띄워 확인한다 (127.0.0.1에서 온 요청 = 내부 프록시) */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Import({ TestcontainersConfiguration.class, TestClockConfiguration.class })
@TestPropertySource(properties = "glucomate.rate-limit.rules.login.limit=1")
@DisplayName("프록시 뒤의 IP별 제한")
class ForwardedAddressTest {

	final HttpClient http = HttpClient.newHttpClient();

	@LocalServerPort
	int port;

	@Test
	@DisplayName("내부 프록시가 적은 X-Forwarded-For의 IP마다 센다")
	void perForwardedClient() throws Exception {
		assertThat(login("203.0.113.1")).isEqualTo(200);
		assertThat(login("203.0.113.2")).isEqualTo(200);
		assertThat(login("203.0.113.1")).isEqualTo(429);
	}

	@Test
	@DisplayName("사용자가 헤더에 IP를 지어내 앞에 붙여도 프록시가 마지막에 적은 IP로 센다")
	void spoofedPrefixIgnored() throws Exception {
		assertThat(login("1.1.1.1, 203.0.113.3")).isEqualTo(200);
		assertThat(login("2.2.2.2, 203.0.113.3")).isEqualTo(429);
	}

	int login(String forwardedFor) throws Exception {
		var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/v1/auth/kakao/login"))
			.header("Content-Type", "application/json")
			.header("X-Forwarded-For", forwardedFor)
			.POST(HttpRequest.BodyPublishers.ofString("{\"socialToken\":\"fake-" + UUID.randomUUID() + "\"}"))
			.build();
		return http.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
	}

}
