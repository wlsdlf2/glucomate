package com.glucomate.common.security;

import java.time.Clock;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import com.nimbusds.jose.jwk.source.ImmutableSecret;

/**
 * Access 토큰 서명(발급)과 검증에 쓰는 같은 비밀키를 한곳에서 만든다.
 */
@Configuration(proxyBeanMethods = false)
public class JwtConfig {

	@Bean
	JwtEncoder jwtEncoder(@Value("${glucomate.auth.jwt-secret}") String secret) {
		return new NimbusJwtEncoder(new ImmutableSecret<>(JwtSecretKey.from(secret)));
	}

	@Bean
	JwtDecoder jwtDecoder(@Value("${glucomate.auth.jwt-secret}") String secret, Clock clock) {
		SecretKey key = JwtSecretKey.from(secret);
		NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
		// 기본 검증(시스템 시계, 60초 허용 오차) 대신 주입받은 Clock으로 정각에 만료시킨다
		decoder.setJwtValidator(new AccessTokenValidator(clock));
		return decoder;
	}

}
