package com.glucomate;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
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

import com.glucomate.support.TestClockConfiguration;
import com.glucomate.support.TestcontainersConfiguration;

/**
 * API 경로 접두사. MockMvc는 서블릿 경로를 직접 부르므로(context-path 무시) 실제 포트로 띄워 확인한다.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Import({ TestcontainersConfiguration.class, TestClockConfiguration.class })
@DisplayName("API 경로")
class ApiBasePathTest {

	private final HttpClient http = HttpClient.newHttpClient();

	@LocalServerPort
	int port;

	@Test
	@DisplayName("API는 API 명세의 Base URL /api/v1 아래에 있다")
	void apiUnderBasePath() throws Exception {
		var response = postLogin("/api/v1/auth/kakao/login");

		assertThat(response.statusCode()).isEqualTo(200);
		assertThat(response.body()).contains("accessToken");
	}

	@Test
	@DisplayName("접두사 없는 경로에는 API가 없다")
	void noApiWithoutBasePath() throws Exception {
		var response = postLogin("/auth/kakao/login");

		assertThat(response.statusCode()).isEqualTo(404);
	}

	@Test
	@DisplayName("상태 확인도 /api/v1 아래에 있다")
	void healthUnderBasePath() throws Exception {
		var response = http.send(HttpRequest.newBuilder(uri("/api/v1/actuator/health")).GET().build(),
				HttpResponse.BodyHandlers.ofString());

		assertThat(response.statusCode()).isEqualTo(200);
		assertThat(response.body()).contains("UP");
	}

	private HttpResponse<String> postLogin(String path) throws IOException, InterruptedException {
		var body = "{\"socialToken\":\"fake-base-path-" + UUID.randomUUID() + "\"}";
		var request = HttpRequest.newBuilder(uri(path))
			.header("Content-Type", "application/json")
			.POST(HttpRequest.BodyPublishers.ofString(body))
			.build();
		return http.send(request, HttpResponse.BodyHandlers.ofString());
	}

	private URI uri(String path) {
		return URI.create("http://localhost:" + port + path);
	}

}
