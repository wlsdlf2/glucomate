package com.glucomate.auth.apple;

import java.util.Optional;
import java.util.function.Function;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import tools.jackson.databind.JsonNode;

/**
 * Apple 로그인 권한(refresh token)의 발급과 폐기. 키 설정이 없으면 아무것도 하지 않는다. 실패해도 로그인 · 탈퇴를 막지 않고,
 * 코드 · 토큰은 로그에 남기지 않는다.
 */
public class AppleGrants {

	private static final Logger log = LoggerFactory.getLogger(AppleGrants.class);

	private final RestClient apple;

	private final String clientId;

	private final AppleClientSecret secret;

	private final TokenCipher cipher;

	/** 교환 응답의 ID 토큰에서 Apple 사용자 ID를 확인한다 */
	private final Function<String, Optional<String>> subjectOf;

	public AppleGrants(RestClient apple, String clientId, AppleClientSecret secret, TokenCipher cipher,
			Function<String, Optional<String>> subjectOf) {
		this.apple = apple;
		this.clientId = clientId;
		this.secret = secret;
		this.cipher = cipher;
		this.subjectOf = subjectOf;
	}

	public static AppleGrants disabled() {
		return new AppleGrants(null, null, null, null, null);
	}

	/** authorizationCode를 refresh token으로 바꿔 암호화한 값. 그 사용자의 코드가 아니거나 실패하면 빈 값 */
	public Optional<String> exchange(String authorizationCode, String subject) {
		if (apple == null) {
			return Optional.empty();
		}
		var form = form();
		form.add("grant_type", "authorization_code");
		form.add("code", authorizationCode);
		try {
			var response = post("/auth/token", form).body(JsonNode.class);
			var refreshToken = response == null ? "" : response.path("refresh_token").asString("");
			if (refreshToken.isEmpty()
					|| !subjectOf.apply(response.path("id_token").asString("")).filter(subject::equals).isPresent()) {
				log.warn("Apple 토큰 교환 결과를 쓸 수 없음");
				return Optional.empty();
			}
			return Optional.of(cipher.encrypt(refreshToken));
		}
		catch (RestClientException e) {
			log.warn("Apple 토큰 교환 실패 error={}", e.getClass().getSimpleName());
			return Optional.empty();
		}
	}

	public void revoke(String encryptedToken) {
		if (apple == null) {
			log.warn("Apple 토큰 폐기 건너뜀: 키 설정 없음");
			return;
		}
		try {
			var form = form();
			form.add("token", cipher.decrypt(encryptedToken));
			form.add("token_type_hint", "refresh_token");
			post("/auth/revoke", form).toBodilessEntity();
		}
		catch (RestClientException | IllegalStateException | IllegalArgumentException e) {
			log.warn("Apple 토큰 폐기 실패 error={}", e.getClass().getSimpleName());
		}
	}

	private MultiValueMap<String, String> form() {
		var form = new LinkedMultiValueMap<String, String>();
		form.add("client_id", clientId);
		form.add("client_secret", secret.create());
		return form;
	}

	private RestClient.ResponseSpec post(String path, MultiValueMap<String, String> form) {
		return apple.post().uri(path).contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form).retrieve();
	}

}
