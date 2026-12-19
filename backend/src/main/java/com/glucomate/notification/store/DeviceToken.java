package com.glucomate.notification.store;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** 푸시 토큰 하나 (한 기기 = 한 계정) */
@Entity
@Table(name = "device_tokens")
public class DeviceToken {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false)
	private Long userId;

	@Column(nullable = false)
	private String platform;

	@Column(nullable = false)
	private String token;

	@Column(nullable = false)
	private Instant lastSeenAt;

	@Column(nullable = false)
	private Instant createdAt;

	protected DeviceToken() {
	}

	public static DeviceToken create(long userId, String platform, String token, Instant now) {
		var device = new DeviceToken();
		device.userId = userId;
		device.platform = platform;
		device.token = token;
		device.lastSeenAt = now;
		device.createdAt = now;
		return device;
	}

	/** 다시 등록: 주인 · 기기 종류 · 마지막 확인 시각을 바꾼다 */
	public void seen(long userId, String platform, Instant now) {
		this.userId = userId;
		this.platform = platform;
		this.lastSeenAt = now;
	}

	public Long getUserId() {
		return userId;
	}

	public String getToken() {
		return token;
	}

	@Override
	public String toString() {
		return "DeviceToken[id=" + id + ", userId=" + userId + ", platform=" + platform + "]";
	}

}
