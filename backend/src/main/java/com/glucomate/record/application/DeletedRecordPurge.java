package com.glucomate.record.application;

import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 지운 혈당 · 식사 · 운동 기록을 보관 기간이 지나면 완전히 삭제한다. 그 기록이 걸린 식사-혈당 짝도 함께 지운다.
 * 식후 알림 예약 상태(notification)는 늦게 도착한 옛 이벤트가 알림을 되살리지 않게 남긴다.
 */
@Service
public class DeletedRecordPurge {

	/** 참조하는 표부터 */
	private static final List<String> PURGE = List.of(
			"""
					delete from meal_glucose_pairs
					where meal_record_id in (select id from meal_records where deleted_at <= :cutoff)
					or before_glucose_id in (select id from glucose_records where deleted_at <= :cutoff)
					or after_glucose_id in (select id from glucose_records where deleted_at <= :cutoff)""",
			"delete from meal_records where deleted_at <= :cutoff",
			"delete from glucose_records where deleted_at <= :cutoff",
			"delete from exercise_records where deleted_at <= :cutoff");

	private final JdbcClient jdbc;

	private final Clock clock;

	private final Duration retention;

	DeletedRecordPurge(JdbcClient jdbc, Clock clock,
			@Value("${glucomate.record.deleted-retention}") Duration retention) {
		if (retention.isNegative() || retention.isZero()) {
			throw new IllegalStateException("설정값은 0보다 커야 합니다: glucomate.record.deleted-retention");
		}
		this.jdbc = jdbc;
		this.clock = clock;
		this.retention = retention;
	}

	@Transactional
	public void run() {
		var cutoff = clock.instant().minus(retention).atOffset(ZoneOffset.UTC);
		PURGE.forEach(sql -> jdbc.sql(sql).param("cutoff", cutoff).update());
	}

}
