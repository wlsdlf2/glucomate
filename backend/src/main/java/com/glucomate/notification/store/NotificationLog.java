package com.glucomate.notification.store;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** 보낸(또는 상한으로 건너뛴) 알림 하나 */
@Entity
@Table(name = "notification_logs")
public class NotificationLog {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false)
	private Long userId;

	@Column(nullable = false)
	private String type;

	private String mealType;

	private Long mealRecordId;

	private Long scheduleId;

	private String dedupKey;

	@Column(nullable = false)
	private String status;

	@Column(nullable = false)
	private Instant scheduledAt;

	private Instant sentAt;

	private String response;

	private Instant respondedAt;

	@Column(nullable = false)
	private Instant createdAt;

	protected NotificationLog() {
	}

	public static NotificationLog of(long userId, String type, String mealType, Long mealRecordId, Long scheduleId,
			String dedupKey, String status, Instant scheduledAt, Instant now) {
		var log = new NotificationLog();
		log.userId = userId;
		log.type = type;
		log.mealType = mealType;
		log.mealRecordId = mealRecordId;
		log.scheduleId = scheduleId;
		log.dedupKey = dedupKey;
		log.status = status;
		log.scheduledAt = scheduledAt;
		log.sentAt = "SENT".equals(status) ? now : null;
		log.createdAt = now;
		return log;
	}

	/** 보낸 결과 (SENT · FAILED · NO_DEVICE). 하루 상한은 SENT만 센다 */
	public void delivered(String status, Instant now) {
		this.status = status;
		this.sentAt = "SENT".equals(status) ? now : null;
	}

	public String getType() {
		return type;
	}

	public String getMealType() {
		return mealType;
	}

	public Long getMealRecordId() {
		return mealRecordId;
	}

	public Instant getSentAt() {
		return sentAt;
	}

	public String getResponse() {
		return response;
	}

	public String getStatus() {
		return status;
	}

	/** 첫 응답만 남긴다 */
	public boolean respond(String response, Instant now) {
		if (this.response != null) {
			return false;
		}
		this.response = response;
		this.respondedAt = now;
		return true;
	}

	public Long getId() {
		return id;
	}

}
