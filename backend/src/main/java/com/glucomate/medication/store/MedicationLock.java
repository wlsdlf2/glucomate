package com.glucomate.medication.store;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * 같은 사용자의 복약 일정 변경(만들기 · 고치기)을 줄 세운다: 같은 자리 확인 · 개수 상한이 동시 요청에 뚫리지 않게. 두 개짜리 키
 * advisory lock, 종류 번호 2 = 복약 (docs/decisions.md 2026-12-18 키 규칙).
 */
@Component
public class MedicationLock {

	private static final int KIND_MEDICATION = 2;

	private static final String LOCK = "select count(*) from (select pg_advisory_xact_lock(?, ?)) locked";

	private final JdbcTemplate jdbc;

	MedicationLock(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	/** 트랜잭션 안에서 불러야 한다 */
	public void lock(long userId) {
		jdbc.queryForObject(LOCK, Long.class, KIND_MEDICATION, (int) (userId ^ (userId >>> 32)));
	}

}
