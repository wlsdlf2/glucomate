package com.glucomate.auth.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doReturn;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.glucomate.auth.account.AuthAccount;
import com.glucomate.auth.account.AuthAccountRepository;
import com.glucomate.auth.domain.SocialProvider;
import com.glucomate.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;

/**
 * 같은 소셜 계정의 첫 로그인이 동시에 두 번 들어온 상황을 재현한다.
 * 실제 동시 요청은 타이밍에 따라 결과가 달라지므로, 두 번째 요청의 계정 조회를 한 번만 비게 만든다
 * (= 다른 요청이 계정을 만들기 직전에 조회한 상태).
 */
@IntegrationTest
@AutoConfigureMockMvc
@DisplayName("동시 첫 로그인")
class ConcurrentFirstLoginTest {

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Autowired
	JwtDecoder jwtDecoder;

	@MockitoSpyBean
	AuthAccountRepository accounts;

	@Test
	@DisplayName("다른 요청이 먼저 계정을 만들었어도 200이고, 같은 사용자 · newUser=false를 돌려준다")
	void secondConcurrentLoginSucceeds() throws Exception {
		var socialId = UUID.randomUUID().toString();
		var firstUserId = userIdOf(login(socialId).andExpect(status().isOk()));
		emptyOnceThenStored(socialId);

		var second = login(socialId)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.newUser").value(false));

		assertThat(userIdOf(second)).isEqualTo(firstUserId);
	}

	@Test
	@DisplayName("그때 사용자 행이 더 생기지 않는다")
	void noOrphanUser() throws Exception {
		var socialId = UUID.randomUUID().toString();
		login(socialId).andExpect(status().isOk());
		var usersBefore = jdbcTemplate.queryForObject("select count(*) from users", Long.class);
		emptyOnceThenStored(socialId);

		login(socialId);

		assertThat(jdbcTemplate.queryForObject("select count(*) from users", Long.class)).isEqualTo(usersBefore);
	}

	/**
	 * 첫 조회는 비어 있고(계정이 생기기 직전에 조회한 요청), 그다음부터는 DB에 저장된 계정을 돌려준다.
	 * 스파이한 리포지토리가 인터페이스라 실제 메서드를 부를 수 없어 DB에서 직접 읽는다.
	 */
	private void emptyOnceThenStored(String socialId) {
		doReturn(Optional.empty()).doAnswer(invocation -> Optional.of(storedAccount(socialId)))
				.when(accounts).findByProviderAndProviderUserId(SocialProvider.KAKAO, socialId);
	}

	private AuthAccount storedAccount(String socialId) {
		var userId = jdbcTemplate.queryForObject(
				"select user_id from auth_accounts where provider = 'KAKAO' and provider_user_id = ?", Long.class,
				socialId);
		return new AuthAccount(userId, SocialProvider.KAKAO, socialId, Instant.EPOCH);
	}

	private ResultActions login(String socialId) throws Exception {
		return mockMvc.perform(post("/auth/kakao/login").contentType(MediaType.APPLICATION_JSON)
				.content("{\"socialToken\": \"fake-" + socialId + "\"}"));
	}

	private String userIdOf(ResultActions result) throws Exception {
		String access = JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.accessToken");
		return jwtDecoder.decode(access).getSubject();
	}

}
