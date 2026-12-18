package com.glucomate.record.application;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * 같은 사용자의 기록 쓰기 요청을 줄 세운다. 짝은 요청 안에서 다른 기록을 읽어 계산하므로, 동시에 온 두 요청(예: 오프라인으로
 * 쌓인 혈당 저장과 식사 수정)이 서로의 변경을 못 보고 계산하지 않게. 트랜잭션이 끝나면 PostgreSQL이 잠금을 푼다.
 *
 * <p>
 * advisory lock 키 규칙: 하나짜리 키(bigint) 공간은 이 잠금(사용자 ID) 전용이다. 다른 잠금은 두 개짜리 키
 * {@code pg_advisory_xact_lock(종류 번호, 키)}를 쓴다. PostgreSQL에서 두 키 공간은 겹치지 않는다 (docs/decisions.md).
 */
@Component
class RecordWriteLock {

	// pg_advisory_xact_lock은 void를 돌려주므로 행 수로 감싸 읽는다
	private static final String LOCK = "select count(*) from (select pg_advisory_xact_lock(?)) locked";

	private final JdbcTemplate jdbc;

	RecordWriteLock(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	/** 트랜잭션 안에서 불러야 한다 */
	void lock(long userId) {
		jdbc.queryForObject(LOCK, Long.class, userId);
	}

}
