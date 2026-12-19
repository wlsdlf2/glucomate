package com.glucomate.medication.store;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.glucomate.medication.domain.MedicationSlot;
import com.glucomate.medication.domain.RepeatType;
import com.glucomate.medication.domain.ScheduleSpec;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** 복약 일정 하나 (시점 단위). 지우면 비활성화해 체크 기록을 남긴다 */
@Entity
@Table(name = "medication_schedules")
public class MedicationSchedule {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false)
	private Long userId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private MedicationSlot slot;

	private LocalTime customTime;

	@JdbcTypeCode(SqlTypes.ARRAY)
	@Column(nullable = false)
	private String[] labels;

	@Enumerated(EnumType.STRING)
	@Column(name = "repeat_type", nullable = false)
	private RepeatType repeat;

	@JdbcTypeCode(SqlTypes.ARRAY)
	@Column(nullable = false)
	private Short[] daysOfWeek;

	@Column(nullable = false)
	private boolean active;

	private Instant deactivatedAt;

	@Column(nullable = false)
	private Instant createdAt;

	@Column(nullable = false)
	private Instant updatedAt;

	protected MedicationSchedule() {
	}

	public static MedicationSchedule create(long userId, ScheduleSpec spec, Instant now) {
		var schedule = new MedicationSchedule();
		schedule.userId = userId;
		schedule.active = true;
		schedule.createdAt = now;
		schedule.apply(spec, now);
		return schedule;
	}

	/** 내용을 바꾼다 (시점은 그대로) */
	public void apply(ScheduleSpec spec, Instant now) {
		this.slot = spec.slot();
		this.customTime = spec.customTime();
		this.labels = spec.labels().toArray(String[]::new);
		this.repeat = spec.repeat();
		this.daysOfWeek = spec.daysOfWeek().stream().sorted().map(d -> (short) d.getValue()).toArray(Short[]::new);
		this.updatedAt = now;
	}

	public void deactivate(Instant now) {
		this.active = false;
		this.deactivatedAt = now;
		this.updatedAt = now;
	}

	public ScheduleSpec spec() {
		return new ScheduleSpec(slot, customTime, List.of(labels), repeat,
				Arrays.stream(daysOfWeek).map(d -> DayOfWeek.of(d)).collect(Collectors.toSet()));
	}

	public Long getId() {
		return id;
	}

	public Long getUserId() {
		return userId;
	}

	public boolean isActive() {
		return active;
	}

	/** 그날(끝 시각 dayEnd 전)에 만들었고, 그날이 끝날 때까지 지우지 않았는지 */
	public boolean presentAtEndOf(Instant dayEnd) {
		return createdAt.isBefore(dayEnd) && (deactivatedAt == null || !deactivatedAt.isBefore(dayEnd));
	}

}
