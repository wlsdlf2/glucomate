package com.glucomate.notification.store;

import java.io.Serializable;
import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

/** 알림 유형 하나의 켜기/끄기 (행이 없으면 켬) */
@Entity
@Table(name = "notification_settings")
@IdClass(NotificationSetting.Key.class)
public class NotificationSetting {

	public record Key(Long userId, String type) implements Serializable {

		public Key() {
			this(null, null);
		}

	}

	@Id
	private Long userId;

	@Id
	private String type;

	@Column(nullable = false)
	private boolean enabled;

	@Column(nullable = false)
	private Instant updatedAt;

	protected NotificationSetting() {
	}

	public static NotificationSetting of(long userId, String type, boolean enabled, Instant now) {
		var setting = new NotificationSetting();
		setting.userId = userId;
		setting.type = type;
		setting.enabled = enabled;
		setting.updatedAt = now;
		return setting;
	}

	public void change(boolean enabled, Instant now) {
		this.enabled = enabled;
		this.updatedAt = now;
	}

	public String getType() {
		return type;
	}

	public boolean isEnabled() {
		return enabled;
	}

}
