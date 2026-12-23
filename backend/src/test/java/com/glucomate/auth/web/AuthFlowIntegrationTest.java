package com.glucomate.auth.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.glucomate.support.IntegrationTest;
import com.glucomate.support.TestClock;
import com.jayway.jsonpath.JsonPath;

/**
 * 가짜 소셜 검증(local · dev · test 프로필)은 "fake-{소셜 사용자 ID}" 형식의 소셜 토큰만 통과시킨다.
 * 테스트끼리 DB를 공유하므로 테스트마다 새 소셜 사용자 ID를 쓴다.
 */
@IntegrationTest
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
@DisplayName("로그인 · 토큰 갱신 · 로그아웃")
class AuthFlowIntegrationTest {

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JwtDecoder jwtDecoder;

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Autowired
	TestClock clock;

	@Nested
	@DisplayName("소셜 로그인")
	class Login {

		@Test
		@DisplayName("처음 로그인하면 사용자를 만들고 newUser=true와 Access · Refresh 토큰을 돌려준다")
		void firstLoginCreatesUser() throws Exception {
			login("kakao", newSocialId())
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.newUser").value(true))
					.andExpect(jsonPath("$.accessToken").isNotEmpty())
					.andExpect(jsonPath("$.refreshToken").isNotEmpty());
		}

		@Test
		@DisplayName("같은 소셜 계정으로 다시 로그인하면 같은 사용자이고 newUser=false다")
		void secondLoginIsSameUser() throws Exception {
			var socialId = newSocialId();
			var first = tokensOf(login("kakao", socialId));

			var second = login("kakao", socialId)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.newUser").value(false));

			assertThat(userIdOf(tokensOf(second))).isEqualTo(userIdOf(first));
		}

		@Test
		@DisplayName("소셜 사용자 ID가 같아도 소셜 종류가 다르면 다른 사용자다")
		void differentProviderIsDifferentUser() throws Exception {
			var socialId = newSocialId();

			var kakao = tokensOf(login("kakao", socialId));
			var google = tokensOf(login("google", socialId));

			assertThat(userIdOf(google)).isNotEqualTo(userIdOf(kakao));
		}

		@Test
		@DisplayName("Access는 30분 뒤, Refresh는 14일 뒤에 만료된다")
		void tokenExpiries() throws Exception {
			login("apple", newSocialId())
					.andExpect(jsonPath("$.accessTokenExpiresAt").value(clock.instant().plus(Duration.ofMinutes(30)).toString()))
					.andExpect(jsonPath("$.refreshTokenExpiresAt").value(clock.instant().plus(Duration.ofDays(14)).toString()));
		}

		@Test
		@DisplayName("소셜 토큰 검증에 실패하면 401 SOCIAL_LOGIN_FAILED")
		void socialVerificationFails() throws Exception {
			// 테스트에서는 카카오에 연결할 수 없어, 네트워크 없이 판정되는 Google 토큰 형식 오류로 본다
			loginWithSocialToken("google", "not-a-valid-social-token")
					.andExpect(status().isUnauthorized())
					.andExpect(jsonPath("$.code").value("SOCIAL_LOGIN_FAILED"));
		}

		@Test
		@DisplayName("소셜 토큰이 비어 있으면 400 VALIDATION_FAILED")
		void blankSocialToken() throws Exception {
			loginWithSocialToken("kakao", "")
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
		}

		@Test
		@DisplayName("지원하지 않는 소셜 종류면 400 VALIDATION_FAILED")
		void unsupportedProvider() throws Exception {
			login("naver", newSocialId())
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
		}

		@Test
		@DisplayName("Refresh 토큰은 DB에 원문이 아니라 SHA-256 해시로 저장된다")
		void refreshTokenStoredAsHash() throws Exception {
			var tokens = tokensOf(login("kakao", newSocialId()));

			var rawCount = jdbcTemplate.queryForObject(
					"select count(*) from refresh_tokens where token_hash = ?", Long.class, tokens.refresh());
			var hashCount = jdbcTemplate.queryForObject(
					"select count(*) from refresh_tokens where token_hash = ?", Long.class, sha256(tokens.refresh()));

			assertThat(rawCount).isZero();
			assertThat(hashCount).isOne();
		}

	}

	@Nested
	@DisplayName("토큰 갱신")
	class Refresh {

		@Test
		@DisplayName("Refresh로 갱신하면 새 Access · Refresh를 받고, 새 Refresh는 이전과 다르다")
		void rotates() throws Exception {
			var tokens = tokensOf(login("kakao", newSocialId()));

			var rotated = tokensOf(refresh(tokens.refresh()).andExpect(status().isOk()));

			assertThat(rotated.refresh()).isNotEqualTo(tokens.refresh());
			assertThat(userIdOf(rotated)).isEqualTo(userIdOf(tokens));
		}

		@Test
		@DisplayName("회전에 쓴 Refresh를 다시 쓰면 401 REFRESH_TOKEN_REUSED")
		void reuseDetected() throws Exception {
			var tokens = tokensOf(login("kakao", newSocialId()));
			refresh(tokens.refresh()).andExpect(status().isOk());

			refresh(tokens.refresh())
					.andExpect(status().isUnauthorized())
					.andExpect(jsonPath("$.code").value("REFRESH_TOKEN_REUSED"));
		}

		@Test
		@DisplayName("재사용이 감지되면 그 사용자의 다른 Refresh(회전으로 받은 새 토큰 · 다른 기기)도 쓸 수 없다")
		void reuseRevokesAllSessionsOfUser() throws Exception {
			var socialId = newSocialId();
			var phone = tokensOf(login("kakao", socialId));
			var tablet = tokensOf(login("kakao", socialId));
			var rotated = tokensOf(refresh(phone.refresh()));

			refresh(phone.refresh()).andExpect(jsonPath("$.code").value("REFRESH_TOKEN_REUSED"));

			refresh(rotated.refresh())
					.andExpect(status().isUnauthorized())
					.andExpect(jsonPath("$.code").value("REFRESH_TOKEN_INVALID"));
			refresh(tablet.refresh())
					.andExpect(status().isUnauthorized())
					.andExpect(jsonPath("$.code").value("REFRESH_TOKEN_INVALID"));
		}

		@Test
		@DisplayName("재사용이 감지돼도 다른 사용자의 Refresh는 그대로 쓸 수 있다")
		void reuseDoesNotAffectOtherUsers() throws Exception {
			var victim = tokensOf(login("kakao", newSocialId()));
			var other = tokensOf(login("kakao", newSocialId()));
			refresh(victim.refresh());
			refresh(victim.refresh()).andExpect(jsonPath("$.code").value("REFRESH_TOKEN_REUSED"));

			refresh(other.refresh()).andExpect(status().isOk());
		}

		@Test
		@DisplayName("발급하지 않은 Refresh면 401 REFRESH_TOKEN_INVALID")
		void unknownToken() throws Exception {
			refresh("never-issued-refresh-token")
					.andExpect(status().isUnauthorized())
					.andExpect(jsonPath("$.code").value("REFRESH_TOKEN_INVALID"));
		}

		@Test
		@DisplayName("발급 14일 뒤의 Refresh는 401 REFRESH_TOKEN_INVALID")
		void expired() throws Exception {
			var tokens = tokensOf(login("kakao", newSocialId()));
			clock.advance(Duration.ofDays(14));

			refresh(tokens.refresh())
					.andExpect(status().isUnauthorized())
					.andExpect(jsonPath("$.code").value("REFRESH_TOKEN_INVALID"));
		}

	}

	@Nested
	@DisplayName("로그아웃")
	class Logout {

		@Test
		@DisplayName("로그아웃하면 204이고, 그 Refresh로는 401 REFRESH_TOKEN_INVALID")
		void logoutRevokesRefresh() throws Exception {
			var tokens = tokensOf(login("kakao", newSocialId()));

			logout(tokens.access(), tokens.refresh()).andExpect(status().isNoContent());

			refresh(tokens.refresh())
					.andExpect(status().isUnauthorized())
					.andExpect(jsonPath("$.code").value("REFRESH_TOKEN_INVALID"));
		}

		@Test
		@DisplayName("로그아웃은 Access 토큰 없이 요청하면 401 UNAUTHORIZED")
		void logoutRequiresAccessToken() throws Exception {
			var tokens = tokensOf(login("kakao", newSocialId()));

			mockMvc.perform(post("/auth/logout").contentType(MediaType.APPLICATION_JSON)
					.content(refreshBody(tokens.refresh())))
					.andExpect(status().isUnauthorized())
					.andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
		}

		@Test
		@DisplayName("다른 사용자의 Refresh로 로그아웃해도 그 토큰은 폐기되지 않는다")
		void cannotRevokeOthersToken() throws Exception {
			var me = tokensOf(login("kakao", newSocialId()));
			var other = tokensOf(login("kakao", newSocialId()));

			logout(me.access(), other.refresh()).andExpect(status().isNoContent());

			refresh(other.refresh()).andExpect(status().isOk());
		}

	}

	@Test
	@DisplayName("로그인 · 갱신 · 로그아웃 로그에 토큰 원문이 남지 않는다")
	void tokensNotLogged(CapturedOutput output) throws Exception {
		var socialToken = "fake-" + newSocialId();
		var tokens = tokensOf(loginWithSocialToken("kakao", socialToken));
		var rotated = tokensOf(refresh(tokens.refresh()));
		refresh(tokens.refresh());
		logout(rotated.access(), rotated.refresh());

		assertThat(output).doesNotContain(socialToken, tokens.refresh(), tokens.access(), rotated.refresh(),
				rotated.access());
	}

	record Tokens(String access, String refresh) {
	}

	private static String newSocialId() {
		return UUID.randomUUID().toString();
	}

	private ResultActions login(String provider, String socialId) throws Exception {
		return loginWithSocialToken(provider, "fake-" + socialId);
	}

	private ResultActions loginWithSocialToken(String provider, String socialToken) throws Exception {
		return mockMvc.perform(post("/auth/" + provider + "/login").contentType(MediaType.APPLICATION_JSON)
				.content("{\"socialToken\": \"" + socialToken + "\"}"));
	}

	private ResultActions refresh(String refreshToken) throws Exception {
		return mockMvc.perform(post("/auth/refresh").contentType(MediaType.APPLICATION_JSON)
				.content(refreshBody(refreshToken)));
	}

	private ResultActions logout(String accessToken, String refreshToken) throws Exception {
		return mockMvc.perform(post("/auth/logout").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(refreshBody(refreshToken)));
	}

	private static String refreshBody(String refreshToken) {
		return "{\"refreshToken\": \"" + refreshToken + "\"}";
	}

	private static Tokens tokensOf(ResultActions result) throws Exception {
		var body = result.andReturn().getResponse().getContentAsString();
		return new Tokens(JsonPath.read(body, "$.accessToken"), JsonPath.read(body, "$.refreshToken"));
	}

	private String userIdOf(Tokens tokens) {
		return jwtDecoder.decode(tokens.access()).getSubject();
	}

	private static String sha256(String value) throws Exception {
		var digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
		return HexFormat.of().formatHex(digest);
	}

}
