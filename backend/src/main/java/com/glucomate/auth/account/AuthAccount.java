package com.glucomate.auth.account;

import java.time.Instant;

import com.glucomate.auth.domain.SocialProvider;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * 소셜 계정과 사용자의 연결. 사용자(users)는 user 모듈 소유라 ID만 들고 있다.
 */
@Entity
@Table(name = "auth_accounts")
public class AuthAccount {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false)
	private Long userId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private SocialProvider provider;

	@Column(nullable = false)
	private String providerUserId;

	@Column(nullable = false)
	private Instant createdAt;

	protected AuthAccount() {
	}

	public AuthAccount(Long userId, SocialProvider provider, String providerUserId, Instant createdAt) {
		this.userId = userId;
		this.provider = provider;
		this.providerUserId = providerUserId;
		this.createdAt = createdAt;
	}

	public Long getUserId() {
		return userId;
	}

}
