package com.glucomate.record.glucose;

import java.time.Instant;
import java.util.Objects;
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

	/**
	 * 같은 clientRequestId로 다시 온 요청이 처음과 같은 내용인지. 시각은 순간으로 비교하고,
	 * recordedAt은 요청에 있을 때만 비교한다 (없으면 처음에 서버가 받은 시각을 저장했으므로).
	 */
	public boolean sameContentAs(GlucoseInput input) {
		return valueMgDl == input.valueMgDl()
				&& measuredAt.equals(input.measuredAt())
				&& context == input.context()
				&& Objects.equals(memo, input.memo())
				&& (input.recordedAt() == null || recordedAt.equals(input.recordedAt()));
	}

	/**
	 * 수정 가능한 항목(수치 · 측정 시각 · 구분 · 메모)을 바꾼다. recordedAt · source는 그대로.
	 */
	public void update(GlucoseInput input, Instant now) {
		valueMgDl = input.valueMgDl();
		measuredAt = input.measuredAt();
		context = input.context();
		memo = input.memo();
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
