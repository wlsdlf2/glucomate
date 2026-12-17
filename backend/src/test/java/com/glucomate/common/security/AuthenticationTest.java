package com.glucomate.common.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import com.glucomate.support.TestClock;
import com.glucomate.support.TestClockConfiguration;
import com.jayway.jsonpath.JsonPath;
import com.nimbusds.jose.jwk.source.ImmutableSecret;

@WebMvcTest(controllers = AuthenticationTest.SecuredProbeController.class)
// 테스트 클래스 안의 클래스는 스캔에서 빠지므로 직접 등록한다. 보안 설정 클래스도 슬라이스에 들어오지 않아 직접 등록한다
@Import({ AuthenticationTest.SecuredProbeController.class, SecurityConfig.class, JwtConfig.class,
		TestClockConfiguration.class })
@ActiveProfiles("test")
@DisplayName("Access 토큰 인증")
class AuthenticationTest {

	static final long USER_ID = 42L;

	static final Duration ACCESS_TTL = Duration.ofMinutes(30);

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JwtEncoder jwtEncoder;

	@Autowired
	TestClock clock;

	@BeforeEach
	void resetClock() {
		clock.reset();
	}

	@Nested
	@DisplayName("토큰이 없거나 잘못됐을 때")
	class Rejected {

		@Test
		@DisplayName("토큰 없이 보호된 API를 요청하면 401 UNAUTHORIZED")
		void noToken() throws Exception {
			mockMvc.perform(get("/test/secured"))
					.andExpect(status().isUnauthorized())
					.andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
		}

		@Test
		@DisplayName("형식이 잘못된 토큰이면 401 UNAUTHORIZED")
		void malformedToken() throws Exception {
			mockMvc.perform(get("/test/secured").header(HttpHeaders.AUTHORIZATION, "Bearer not-a-jwt"))
					.andExpect(status().isUnauthorized())
					.andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
		}

		@Test
		@DisplayName("다른 키로 서명한 토큰이면 401 UNAUTHORIZED")
		void foreignSignature() throws Exception {
			var now = clock.instant();

			mockMvc.perform(get("/test/secured").header(HttpHeaders.AUTHORIZATION,
					bearer(foreignEncoder(), now, now.plus(ACCESS_TTL))))
					.andExpect(status().isUnauthorized())
					.andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
		}

		@Test
		@DisplayName("다른 키로 서명한 만료 토큰은 AUTH_TOKEN_EXPIRED가 아니라 UNAUTHORIZED다 (갱신을 시도하게 하지 않는다)")
		void foreignSignatureEvenIfExpired() throws Exception {
			var issuedAt = clock.instant();
			clock.advance(Duration.ofHours(1));

			mockMvc.perform(get("/test/secured").header(HttpHeaders.AUTHORIZATION,
					bearer(foreignEncoder(), issuedAt, issuedAt.plus(ACCESS_TTL))))
					.andExpect(status().isUnauthorized())
					.andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
		}

		@Test
		@DisplayName("토큰 없이 없는 경로를 요청하면 404가 아니라 401이다 (경로가 있는지 드러내지 않는다)")
		void unknownPathWithoutToken() throws Exception {
			mockMvc.perform(get("/test/no-such-path"))
					.andExpect(status().isUnauthorized())
					.andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
		}

		@Test
		@DisplayName("401 응답의 traceId는 X-Trace-Id 헤더와 같다")
		void traceIdMatchesHeader() throws Exception {
			var response = mockMvc.perform(get("/test/secured"))
					.andExpect(status().isUnauthorized())
					.andReturn()
					.getResponse();

			var headerTraceId = response.getHeader("X-Trace-Id");
			assertThat(headerTraceId).isNotBlank();
			assertThat(JsonPath.<String>read(response.getContentAsString(), "$.traceId")).isEqualTo(headerTraceId);
		}

	}

	@Nested
	@DisplayName("유효한 토큰")
	class Accepted {

		@Test
		@DisplayName("유효한 토큰이면 컨트롤러가 토큰의 사용자 ID를 받는다")
		void resolvesUserId() throws Exception {
			mockMvc.perform(get("/test/secured").header(HttpHeaders.AUTHORIZATION, validBearer()))
					.andExpect(status().isOk())
					.andExpect(content().string(String.valueOf(USER_ID)));
		}

		@Test
		@DisplayName("POST 요청도 CSRF 토큰 없이 처리된다 (세션 쿠키를 쓰지 않는 API)")
		void postWithoutCsrfToken() throws Exception {
			mockMvc.perform(post("/test/secured").header(HttpHeaders.AUTHORIZATION, validBearer()))
					.andExpect(status().isOk())
					.andExpect(content().string(String.valueOf(USER_ID)));
		}

	}

	@Nested
	@DisplayName("만료 경계 (auth.access-token-ttl 30분)")
	class Expiry {

		@ParameterizedTest(quoteTextArguments = false, name = "발급 {0} 후에는 통과한다")
		@CsvSource({ "0초, PT0S", "29분 59초, PT29M59S" })
		void acceptedBeforeExpiry(String label, Duration elapsed) throws Exception {
			var token = validBearer();
			clock.advance(elapsed);

			mockMvc.perform(get("/test/secured").header(HttpHeaders.AUTHORIZATION, token))
					.andExpect(status().isOk());
		}

		@ParameterizedTest(quoteTextArguments = false, name = "발급 {0} 후에는 401 AUTH_TOKEN_EXPIRED")
		@CsvSource({ "30분, PT30M", "30분 1초, PT30M1S", "하루, P1D" })
		void expiredFromExpiry(String label, Duration elapsed) throws Exception {
			var token = validBearer();
			clock.advance(elapsed);

			mockMvc.perform(get("/test/secured").header(HttpHeaders.AUTHORIZATION, token))
					.andExpect(status().isUnauthorized())
					.andExpect(jsonPath("$.code").value("AUTH_TOKEN_EXPIRED"));
		}

	}

	@Nested
	@DisplayName("공개 경로")
	class PublicPaths {

		@ParameterizedTest(quoteTextArguments = false, name = "{0} 경로는 토큰 없이 요청할 수 있다")
		@ValueSource(strings = { "/auth/kakao/login", "/auth/refresh" })
		void withoutToken(String path) throws Exception {
			mockMvc.perform(post(path))
					.andExpect(status().isOk());
		}

		@ParameterizedTest(quoteTextArguments = false, name = "{0} 경로는 만료된 Access 토큰이 붙어 있어도 처리된다")
		@ValueSource(strings = { "/auth/kakao/login", "/auth/refresh" })
		void ignoresExpiredAccessToken(String path) throws Exception {
			var token = validBearer();
			clock.advance(Duration.ofHours(1));

			mockMvc.perform(post(path).header(HttpHeaders.AUTHORIZATION, token))
					.andExpect(status().isOk());
		}

	}

	/** 지금(TestClock) 발급해 30분 뒤 만료되는, 앱의 키로 서명한 토큰 */
	private String validBearer() {
		var now = clock.instant();
		return bearer(jwtEncoder, now, now.plus(ACCESS_TTL));
	}

	private static String bearer(JwtEncoder encoder, Instant issuedAt, Instant expiresAt) {
		var claims = JwtClaimsSet.builder()
				.subject(String.valueOf(USER_ID))
				.issuedAt(issuedAt)
				.expiresAt(expiresAt)
				.build();
		var header = JwsHeader.with(MacAlgorithm.HS256).build();
		return "Bearer " + encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
	}

	private static JwtEncoder foreignEncoder() {
		return new NimbusJwtEncoder(new ImmutableSecret<>(JwtSecretKey.from("another-app-secret-0123456789abcdef")));
	}

	// @TestComponent: 전체 앱 테스트(@SpringBootTest)의 컴포넌트 스캔에 섞이지 않게 한다
	@TestComponent
	@RestController
	static class SecuredProbeController {

		@GetMapping("/test/secured")
		String get(@CurrentUserId Long userId) {
			return String.valueOf(userId);
		}

		@PostMapping("/test/secured")
		String post(@CurrentUserId Long userId) {
			return String.valueOf(userId);
		}

		@PostMapping({ "/auth/{provider}/login", "/auth/refresh" })
		String publicEndpoint() {
			return "ok";
		}

	}

}
