package com.glucomate.auth.token;

import java.time.Instant;

import com.glucomate.auth.domain.RefreshTokenState;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * 발급한 Refresh 토큰. 원문은 저장하지 않고 SHA-256 해시만 둔다.
 */
@Entity
@Table(name = "refresh_tokens")
public class RefreshToken {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false)
	private Long userId;

	@Column(nullable = false)
	private String tokenHash;

	@Column(nullable = false)
	private Instant issuedAt;

	@Column(nullable = false)
	private Instant expiresAt;

	private Instant usedAt;

	private Instant revokedAt;

	protected RefreshToken() {
	}

	public RefreshToken(Long userId, String tokenHash, Instant issuedAt, Instant expiresAt) {
		this.userId = userId;
		this.tokenHash = tokenHash;
		this.issuedAt = issuedAt;
		this.expiresAt = expiresAt;
	}

	public Long getId() {
		return id;
	}

	public Long getUserId() {
		return userId;
	}

	public RefreshTokenState state() {
		return new RefreshTokenState(issuedAt, expiresAt, usedAt, revokedAt);
	}

}
