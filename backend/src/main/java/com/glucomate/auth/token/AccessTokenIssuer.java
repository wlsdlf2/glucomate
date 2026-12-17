package com.glucomate.auth.token;

import java.time.Clock;
import java.time.Duration;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

/**
 * 사용자 ID를 subject로 담은 Access 토큰을 발급한다.
 */
public class AccessTokenIssuer {

	private final JwtEncoder encoder;

	private final Clock clock;

	private final Duration ttl;

	/**
	 * @param ttl Access 유효 기간 (설정값 표 auth.access-token-ttl)
	 */
	public AccessTokenIssuer(JwtEncoder encoder, Clock clock, Duration ttl) {
		this.encoder = encoder;
		this.clock = clock;
		this.ttl = ttl;
	}

	public AccessToken issue(long userId) {
		var issuedAt = clock.instant();
		var expiresAt = issuedAt.plus(ttl);
		var claims = JwtClaimsSet.builder()
				.subject(String.valueOf(userId))
				.issuedAt(issuedAt)
				.expiresAt(expiresAt)
				.build();
		var header = JwsHeader.with(MacAlgorithm.HS256).build();
		var value = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
		return new AccessToken(value, expiresAt);
	}

}
