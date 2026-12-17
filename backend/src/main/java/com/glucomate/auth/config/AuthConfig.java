package com.glucomate.auth.config;

import java.time.Clock;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jwt.JwtEncoder;

import com.glucomate.auth.AuthErrorCode;
import com.glucomate.auth.domain.RefreshTokenPolicy;
import com.glucomate.auth.token.AccessTokenIssuer;
import com.glucomate.common.error.ErrorCodes;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(AuthProperties.class)
class AuthConfig {

	@Bean
	AccessTokenIssuer accessTokenIssuer(JwtEncoder jwtEncoder, Clock clock, AuthProperties properties) {
		return new AccessTokenIssuer(jwtEncoder, clock, properties.accessTokenTtl());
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
