package com.glucomate.auth.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * glucomate.auth.* (설정값 표 7절). 서명 키(jwt-secret)는 common.security.JwtConfig가 읽는다.
 */
@ConfigurationProperties(prefix = "glucomate.auth")
public record AuthProperties(Duration accessTokenTtl, Duration refreshTokenTtl) {

}
