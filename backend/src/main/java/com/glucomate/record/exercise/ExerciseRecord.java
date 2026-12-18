package com.glucomate.record.exercise;

import java.time.Instant;
import java.util.UUID;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.glucomate.record.domain.exercise.ExerciseInput;
import com.glucomate.record.domain.exercise.ExerciseIntensity;
import com.glucomate.record.domain.exercise.ExerciseKind;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "exercise_records")
public class ExerciseRecord {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false)
	private Long userId;

	@Column(nullable = false)
	private UUID clientRequestId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private ExerciseKind kind;

	@Column(nullable = false)
	private Instant startedAt;

	@JdbcTypeCode(SqlTypes.SMALLINT)
	@Column(nullable = false)
	private Integer durationMin;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private ExerciseIntensity intensity;

	@Column(nullable = false)
	private Instant recordedAt;

	@Version
	@Column(nullable = false)
	private Long version;

	@Column(nullable = false)
	private Instant createdAt;

	@Column(nullable = false)
	private Instant updatedAt;

	private Instant deletedAt;

	protected ExerciseRecord() {
	}

	public static ExerciseRecord create(long userId, UUID clientRequestId, ExerciseInput input, Instant recordedAt,
			Instant now) {
		var record = new ExerciseRecord();
		record.userId = userId;
		record.clientRequestId = clientRequestId;
		record.kind = input.kind();
		record.startedAt = input.startedAt();
		record.durationMin = input.durationMin();
		record.intensity = input.intensity();
		record.recordedAt = recordedAt;
		record.createdAt = now;
		record.updatedAt = now;
		return record;
	}

	/**
	 * 같은 clientRequestId로 다시 온 요청이 처음과 같은 내용인지. recordedAt은 요청에 있을 때만 비교한다.
	 */
	public boolean sameContentAs(ExerciseInput input) {
		return kind == input.kind()
				&& startedAt.equals(input.startedAt())
				&& durationMin == input.durationMin()
				&& intensity == input.intensity()
				&& (input.recordedAt() == null || recordedAt.equals(input.recordedAt()));
	}

	/**
	 * 수정 가능한 항목(종류 · 시작 시각 · 운동 시간 · 강도)을 바꾼다. recordedAt은 그대로.
	 */
	public void update(ExerciseInput input, Instant now) {
		kind = input.kind();
		startedAt = input.startedAt();
		durationMin = input.durationMin();
		intensity = input.intensity();
		updatedAt = now;
	}

	/** 삭제 (soft delete). 행은 남기고 조회 · 수정 대상에서 뺀다 */
	public void delete(Instant now) {
		deletedAt = now;
		updatedAt = now;
	}

	public boolean isDeleted() {
		return deletedAt != null;
	}

	public Long getVersion() {
		return version;
	}

	public Long getId() {
		return id;
	}

	public Long getUserId() {
		return userId;
	}

	public ExerciseKind getKind() {
		return kind;
	}

	public Instant getStartedAt() {
		return startedAt;
	}

	public Integer getDurationMin() {
		return durationMin;
	}

	public ExerciseIntensity getIntensity() {
		return intensity;
	}

	public Instant getRecordedAt() {
		return recordedAt;
	}

}
