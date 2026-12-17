package com.glucomate.user.consent;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * 동의 · 철회 한 번이 한 행. 기존 행은 바꾸지 않는다.
 */
@Entity
@Table(name = "consents")
public class Consent {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false)
	private Long userId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private ConsentType type;

	@Column(nullable = false)
	private String version;

	@Column(nullable = false)
	private boolean agreed;

	private Instant agreedAt;

	private Instant revokedAt;

	protected Consent() {
	}

	public static Consent of(Long userId, ConsentType type, String version, boolean agreed, Instant now) {
		var consent = new Consent();
		consent.userId = userId;
		consent.type = type;
		consent.version = version;
		consent.agreed = agreed;
		if (agreed) {
			consent.agreedAt = now;
		}
		else {
			consent.revokedAt = now;
		}
		return consent;
	}

	public ConsentType getType() {
		return type;
	}

	public String getVersion() {
		return version;
	}

	public boolean isAgreed() {
		return agreed;
	}

	public Instant getAgreedAt() {
		return agreedAt;
	}

	public Instant getRevokedAt() {
		return revokedAt;
	}

}
