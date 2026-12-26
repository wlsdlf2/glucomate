package com.glucomate.auth.config;

import java.time.Clock;
import java.util.List;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestTemplate;

import com.glucomate.auth.AuthErrorCode;
import com.glucomate.auth.apple.AppleClientSecret;
import com.glucomate.auth.apple.AppleGrants;
import com.glucomate.auth.apple.AppleNotificationVerifier;
import com.glucomate.auth.apple.TokenCipher;
import com.glucomate.auth.domain.SocialProvider;
import com.glucomate.auth.domain.RefreshTokenPolicy;
import com.glucomate.auth.social.ProviderSocialTokenVerifier;
import com.glucomate.auth.token.AccessTokenIssuer;
import com.glucomate.common.error.ErrorCodes;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(AuthProperties.class)
class AuthConfig {

	@Bean
	AccessTokenIssuer accessTokenIssuer(JwtEncoder jwtEncoder, Clock clock, AuthProperties properties) {
		return new AccessTokenIssuer(jwtEncoder, clock, properties.accessTokenTtl());
	}

	// NimbusJwtDecoder의 타임아웃 설정은 RestOperations만 받는다 (RestTemplate은 제거 예정)
	@SuppressWarnings("removal")
	@Bean
	ProviderSocialTokenVerifier providerSocialTokenVerifier(AuthProperties properties, Clock clock) {
		var social = properties.social();
		// 타임아웃 없이 멈추면 로그인 요청이 서버 스레드를 붙잡는다
		var factory = new SimpleClientHttpRequestFactory();
		factory.setConnectTimeout(social.connectTimeout());
		factory.setReadTimeout(social.readTimeout());
		var kakao = RestClient.builder().requestFactory(factory).baseUrl(social.kakaoBaseUrl()).build();
		// 공개 키는 첫 검증 때 받아 캐시한다 (시작할 때 네트워크가 필요 없음)
		var google = NimbusJwtDecoder.withJwkSetUri(social.googleJwkSetUri())
			.restOperations(new RestTemplate(factory))
			.build();
		var apple = NimbusJwtDecoder.withJwkSetUri(social.appleJwkSetUri())
			.restOperations(new RestTemplate(factory))
			.build();
		return new ProviderSocialTokenVerifier(kakao, social.kakaoAppId(), google, social.googleClientId(), apple,
				social.appleClientId(), clock);
	}

	@Bean
	AppleGrants appleGrants(AuthProperties properties, Clock clock, ProviderSocialTokenVerifier verifier) {
		var apple = properties.apple();
		var secrets = List.of(apple.teamId(), apple.keyId(), apple.privateKey(), apple.tokenEncryptionKey());
		if (secrets.stream().allMatch(String::isBlank)) {
			return AppleGrants.disabled();
		}
		if (secrets.stream().anyMatch(String::isBlank)) {
			throw new IllegalStateException(
					"glucomate.auth.apple의 team-id · key-id · private-key · token-encryption-key는 모두 넣거나 모두 비워야 합니다");
		}
		var social = properties.social();
		var factory = new SimpleClientHttpRequestFactory();
		factory.setConnectTimeout(social.connectTimeout());
		factory.setReadTimeout(social.readTimeout());
		var client = RestClient.builder().requestFactory(factory).baseUrl(apple.baseUrl()).build();
		return new AppleGrants(client, social.appleClientId(),
				new AppleClientSecret(apple.teamId(), apple.keyId(), social.appleClientId(), apple.privateKey(), clock),
				new TokenCipher(apple.tokenEncryptionKey()), idToken -> verifier.verify(SocialProvider.APPLE, idToken));
	}

	@SuppressWarnings("removal")
	@Bean
	AppleNotificationVerifier appleNotificationVerifier(AuthProperties properties, Clock clock) {
		var social = properties.social();
		var factory = new SimpleClientHttpRequestFactory();
		factory.setConnectTimeout(social.connectTimeout());
		factory.setReadTimeout(social.readTimeout());
		var decoder = NimbusJwtDecoder.withJwkSetUri(social.appleJwkSetUri())
				.restOperations(new RestTemplate(factory))
				.build();
		return new AppleNotificationVerifier(decoder, social.appleClientId(), clock);
	}

	@Bean
	ErrorCodes authErrorCodes() {
		return ErrorCodes.of(AuthErrorCode.values());
	}

	@Bean
	RefreshTokenPolicy refreshTokenPolicy(AuthProperties properties) {
		return new RefreshTokenPolicy(properties.refreshTokenTtl());
	}

}
