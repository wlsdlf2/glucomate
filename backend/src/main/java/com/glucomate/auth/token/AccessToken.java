package com.glucomate.auth.token;

import java.time.Instant;

/**
 * 발급한 Access 토큰과 만료 시각.
 */
public record AccessToken(String value, Instant expiresAt) {

}
