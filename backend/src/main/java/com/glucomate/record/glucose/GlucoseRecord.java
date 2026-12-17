package com.glucomate.record.glucose;

import java.time.Instant;
import java.util.UUID;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.glucomate.record.domain.glucose.GlucoseContext;
import com.glucomate.record.domain.glucose.GlucoseInput;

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
@Table(name = "glucose_records")
public class GlucoseRecord {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false)
	private Long userId;

	@Column(nullable = false)
	private UUID clientRequestId;

	@JdbcTypeCode(SqlTypes.SMALLINT)
	@Column(nullable = false)
	private Integer valueMgDl;

	@Column(nullable = false)
	private Instant measuredAt;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private GlucoseContext context;

	@Column(nullable = false)
	private String source;

	private String memo;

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

	protected GlucoseRecord() {
	}

	public static GlucoseRecord create(long userId, UUID clientRequestId, GlucoseInput input, Instant recordedAt,
			Instant now) {
		var record = new GlucoseRecord();
		record.userId = userId;
		record.clientRequestId = clientRequestId;
		record.valueMgDl = input.valueMgDl();
		record.measuredAt = input.measuredAt();
		record.context = input.context();
		record.source = "MANUAL";
		record.memo = input.memo();
		record.recordedAt = recordedAt;
		record.createdAt = now;
		record.updatedAt = now;
		return record;
	}

	public Long getId() {
		return id;
	}

	public Long getUserId() {
		return userId;
	}

	public Integer getValueMgDl() {
		return valueMgDl;
	}

	public Instant getMeasuredAt() {
		return measuredAt;
	}

	public GlucoseContext getContext() {
		return context;
	}

	public String getMemo() {
		return memo;
	}

	public Instant getRecordedAt() {
		return recordedAt;
	}

}
