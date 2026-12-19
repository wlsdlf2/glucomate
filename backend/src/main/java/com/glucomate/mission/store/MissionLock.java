package com.glucomate.mission.store;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * 같은 사용자의 실험 변경(제안 채우기 · 수락 · 진행 계산)을 줄 세운다. 두 개짜리 키 advisory lock, 종류 번호 1 = 실험
 * (docs/decisions.md 2026-12-18 키 규칙). 사용자 ID를 int로 접어 쓰므로 다른 사용자와 겹치면 기다리기만 한다.
 */
@Component
public class MissionLock {

	private static final int KIND_MISSION = 1;

	private static final String LOCK = "select count(*) from (select pg_advisory_xact_lock(?, ?)) locked";

	private final JdbcTemplate jdbc;

	MissionLock(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	/** 트랜잭션 안에서 불러야 한다 */
	public void lock(long userId) {
		jdbc.queryForObject(LOCK, Long.class, KIND_MISSION, (int) (userId ^ (userId >>> 32)));
	}

}
