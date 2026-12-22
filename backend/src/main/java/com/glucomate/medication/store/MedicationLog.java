package com.glucomate.medication.store;

import java.time.Instant;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** 복약 체크 하나 (일정 · 날짜당 한 줄, 다시 체크하면 수정) */
@Entity
@Table(name = "medication_logs")
public class MedicationLog {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false)
	private Long scheduleId;

	@Column(nullable = false)
	private Long userId;

	@Column(nullable = false)
	private LocalDate scheduledDate;

	/** TAKEN · MISSED */
	@Column(nullable = false)
	private String status;

	/** NOTIFICATION · HOME · MEAL_FLOW */
	@Column(nullable = false)
	private String source;

	@Column(nullable = false)
	private Instant checkedAt;

	@Column(nullable = false)
	private Instant createdAt;

	protected MedicationLog() {
	}

	public static MedicationLog create(long scheduleId, long userId, LocalDate date, String status, String source,
			Instant now) {
		var log = new MedicationLog();
		log.scheduleId = scheduleId;
		log.userId = userId;
		log.scheduledDate = date;
		log.createdAt = now;
		log.change(status, source, now);
		return log;
	}

	public void change(String status, String source, Instant now) {
		this.status = status;
		this.source = source;
		this.checkedAt = now;
	}

	public Long getScheduleId() {
		return scheduleId;
	}

	public LocalDate getScheduledDate() {
		return scheduledDate;
	}

	public String getStatus() {
		return status;
	}

	public Instant getCheckedAt() {
		return checkedAt;
	}

}
