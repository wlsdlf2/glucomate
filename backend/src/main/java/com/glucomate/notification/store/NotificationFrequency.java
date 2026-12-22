package com.glucomate.notification.store;

import java.io.Serializable;
import java.time.Instant;

import com.glucomate.notification.domain.FrequencyLevel;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

/** 조절한 알림 빈도 하나. FULL로 돌아와도 행을 남겨 그 뒤에 보낸 알림부터 다시 센다 */
@Entity
@Table(name = "notification_frequencies")
@IdClass(NotificationFrequency.Key.class)
public class NotificationFrequency {

	public record Key(Long userId, String alarmKey) implements Serializable {

		public Key() {
			this(null, null);
		}

	}

	@Id
	private Long userId;

	@Id
	private String alarmKey;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private FrequencyLevel level;

	@Column(nullable = false)
	private Instant adjustedAt;

	protected NotificationFrequency() {
	}

	public static NotificationFrequency of(long userId, String alarmKey, FrequencyLevel level, Instant now) {
		var frequency = new NotificationFrequency();
		frequency.userId = userId;
		frequency.alarmKey = alarmKey;
		frequency.level = level;
		frequency.adjustedAt = now;
		return frequency;
	}

	public void change(FrequencyLevel level, Instant now) {
		this.level = level;
		this.adjustedAt = now;
	}

	public String getAlarmKey() {
		return alarmKey;
	}

	public FrequencyLevel getLevel() {
		return level;
	}

	public Instant getAdjustedAt() {
		return adjustedAt;
	}

}
