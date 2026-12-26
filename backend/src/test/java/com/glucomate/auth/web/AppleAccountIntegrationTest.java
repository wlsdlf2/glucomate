package com.glucomate.auth.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;

import com.glucomate.auth.apple.AppleGrants;
import com.glucomate.auth.apple.AppleNotification;
import com.glucomate.auth.apple.AppleNotificationVerifier;
import com.glucomate.auth.domain.SocialProvider;
import com.glucomate.auth.social.SocialTokenVerifier;
import com.glucomate.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;

@IntegrationTest
@AutoConfigureMockMvc
@DisplayName("Apple 계정 연결")
class AppleAccountIntegrationTest {

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JdbcClient jdbc;

	@MockitoBean
	AppleGrants grants;

	@MockitoSpyBean
	SocialTokenVerifier verifier;

	@MockitoBean
	AppleNotificationVerifier notifications;

	@Test
	@DisplayName("authorizationCode를 보내면 암호화한 토큰을 저장하고, 탈퇴하면 폐기를 요청한다")
	void storesAndRevokes() throws Exception {
		var user = UUID.randomUUID().toString();
		when(grants.exchange("the-code", user)).thenReturn(Optional.of("encrypted-1"));

		var access = JsonPath.<String>read(login(user, "the-code"), "$.accessToken");
		assertThat(storedToken(user)).contains("encrypted-1");

		mockMvc.perform(delete("/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + access))
			.andExpect(status().is2xxSuccessful());
		verify(grants).revoke("encrypted-1");
	}

	@Test
	@DisplayName("authorizationCode가 없으면 교환하지 않는다")
	void withoutCode() throws Exception {
		var user = UUID.randomUUID().toString();

		login(user, null);

		verify(grants, never()).exchange(anyString(), anyString());
		assertThat(storedToken(user)).isEmpty();
	}

	@Test
	@DisplayName("동의 철회 알림이 오면 로그아웃되고 저장한 토큰을 지운다. 계정은 남는다")
	void consentRevokedSignsOut() throws Exception {
		var user = UUID.randomUUID().toString();
		when(grants.exchange("the-code", user)).thenReturn(Optional.of("encrypted-1"));
		var refresh = JsonPath.<String>read(login(user, "the-code"), "$.refreshToken");
		when(notifications.verify("signed")).thenReturn(Optional.of(new AppleNotification("consent-revoked", user)));

		notify("signed").andExpect(status().isOk());

		mockMvc.perform(post("/auth/refresh").contentType(MediaType.APPLICATION_JSON)
			.content("{\"refreshToken\": \"" + refresh + "\"}")).andExpect(status().isUnauthorized());
		assertThat(storedToken(user)).isEmpty();
		assertThat(accounts(user)).isOne();
	}

	@ParameterizedTest
	@ValueSource(strings = { "account-deleted", "account-delete" })
	@DisplayName("Apple 계정 삭제 알림이 오면 탈퇴처럼 데이터를 지운다. 같은 알림이 다시 와도 받는다")
	void accountDeletedWithdraws(String type) throws Exception {
		var user = UUID.randomUUID().toString();
		when(grants.exchange("the-code", user)).thenReturn(Optional.of("encrypted-1"));
		var body = login(user, "the-code");
		var refresh = JsonPath.<String>read(body, "$.refreshToken");
		var userId = jdbc.sql("select user_id from auth_accounts where provider_user_id = :id")
			.param("id", user)
			.query(Long.class)
			.single();
		when(notifications.verify("signed")).thenReturn(Optional.of(new AppleNotification(type, user)));

		notify("signed").andExpect(status().isOk());
		notify("signed").andExpect(status().isOk());

		assertThat(accounts(user)).isZero();
		assertThat(jdbc.sql("select count(*) from users where id = :id").param("id", userId).query(Integer.class)
			.single()).isZero();
		mockMvc.perform(post("/auth/refresh").contentType(MediaType.APPLICATION_JSON)
			.content("{\"refreshToken\": \"" + refresh + "\"}")).andExpect(status().isUnauthorized());
	}

	@Test
	@DisplayName("로그인 요청의 nonce를 토큰 검증에 넘긴다")
	void passesNonce() throws Exception {
		var user = UUID.randomUUID().toString();

		mockMvc
			.perform(post("/auth/apple/login").contentType(MediaType.APPLICATION_JSON)
				.content("{\"socialToken\": \"fake-" + user + "\", \"nonce\": \"raw-nonce\"}"))
			.andExpect(status().isOk());

		verify(verifier).verify(SocialProvider.APPLE, "fake-" + user, "raw-nonce");
	}

	@Test
	@DisplayName("모르는 사용자의 계정 삭제 알림은 그냥 받는다")
	void unknownUserDeleted() throws Exception {
		when(notifications.verify("signed"))
			.thenReturn(Optional.of(new AppleNotification("account-deleted", UUID.randomUUID().toString())));

		notify("signed").andExpect(status().isOk());
	}

	@Test
	@DisplayName("검증하지 못한 알림은 401이다")
	void badNotification() throws Exception {
		when(notifications.verify("forged")).thenReturn(Optional.empty());

		notify("forged").andExpect(status().isUnauthorized());
	}

	private org.springframework.test.web.servlet.ResultActions notify(String payload) throws Exception {
		return mockMvc.perform(post("/auth/apple/notifications").contentType(MediaType.APPLICATION_JSON)
			.content("{\"payload\": \"" + payload + "\"}"));
	}

	private String login(String socialToken, String code) throws Exception {
		var extra = code == null ? "" : ", \"authorizationCode\": \"" + code + "\"";
		return mockMvc
			.perform(post("/auth/apple/login").contentType(MediaType.APPLICATION_JSON)
				.content("{\"socialToken\": \"fake-" + socialToken + "\"" + extra + "}"))
			.andExpect(status().isOk())
			.andReturn()
			.getResponse()
			.getContentAsString();
	}

	private Optional<String> storedToken(String user) {
		return jdbc.sql(
				"select apple_refresh_token from auth_accounts where provider_user_id = :id and apple_refresh_token is not null")
			.param("id", user)
			.query(String.class)
			.optional();
	}

	private int accounts(String user) {
		return jdbc.sql("select count(*) from auth_accounts where provider_user_id = :id")
			.param("id", user)
			.query(Integer.class)
			.single();
	}

}
