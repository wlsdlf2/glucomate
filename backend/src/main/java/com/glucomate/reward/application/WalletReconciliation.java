package com.glucomate.reward.application;

import java.sql.Timestamp;
import java.time.Clock;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 지갑 잔액(캐시)을 원장 합과 맞춘다. 다르면 원장 기준으로 고치고 사용자 ID만 남긴다 */
@Service
public class WalletReconciliation {

	private static final Logger log = LoggerFactory.getLogger(WalletReconciliation.class);

	private final JdbcTemplate jdbc;

	private final Clock clock;

	WalletReconciliation(JdbcTemplate jdbc, Clock clock) {
		this.jdbc = jdbc;
		this.clock = clock;
	}

	/**
	 * @return 고친 지갑 수
	 */
	@Transactional
	public int run() {
		// 원장이 비어 있는 지갑은 합을 0으로 본다
		List<Long> fixed = jdbc.queryForList("""
				update user_wallets w set balance = s.total, version = w.version + 1, updated_at = ?
				from (select w2.user_id, coalesce(sum(l.amount), 0) as total
				      from user_wallets w2 left join reward_ledger l on l.user_id = w2.user_id
				      group by w2.user_id) s
				where w.user_id = s.user_id and w.balance <> s.total
				returning w.user_id""", Long.class, Timestamp.from(clock.instant()));
		if (!fixed.isEmpty()) {
			log.warn("별사탕 잔액을 원장 기준으로 고침 users={}", fixed);
		}
		return fixed.size();
	}

}
