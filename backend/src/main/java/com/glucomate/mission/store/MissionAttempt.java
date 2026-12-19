package com.glucomate.mission.store;

import java.time.Instant;
import java.time.LocalDate;

import com.glucomate.mission.domain.PerformedDay;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** 실험을 수행한 날 하나 (실험 · 날짜당 한 줄) */
@Entity
@Table(name = "mission_attempts")
public class MissionAttempt {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false)
	private Long userMissionId;

	@Column(nullable = false)
	private LocalDate localDate;

	@Column(nullable = false)
	private String recordType;

	@Column(nullable = false)
	private Long recordId;

	@Column(nullable = false)
	private Instant performedAt;

	@Column(nullable = false)
	private Instant createdAt;

	protected MissionAttempt() {
	}

	public static MissionAttempt of(long missionId, PerformedDay day, Instant now) {
		var attempt = new MissionAttempt();
		attempt.userMissionId = missionId;
		attempt.localDate = day.date();
		attempt.recordType = day.recordType();
		attempt.recordId = day.recordId();
		attempt.performedAt = day.performedAt();
		attempt.createdAt = now;
		return attempt;
	}

	/** 같은 날의 근거 기록이 바뀌었으면 (먼저 수행한 기록을 지움 등) 바꾼다 */
	public void evidence(PerformedDay day) {
		recordType = day.recordType();
		recordId = day.recordId();
		performedAt = day.performedAt();
	}

	public LocalDate getLocalDate() {
		return localDate;
	}

	public Long getRecordId() {
		return recordId;
	}

	public String getRecordType() {
		return recordType;
	}

}
