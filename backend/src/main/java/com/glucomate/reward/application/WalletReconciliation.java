package com.glucomate.reward.application;

import java.sql.Timestamp;
import java.time.Clock;
import java.util.ArrayList;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/** 지갑 잔액(캐시)을 원장 합과 맞춘다. 다르면 원장 기준으로 고치고 사용자 ID만 남긴다 */
@Service
public class WalletReconciliation {

	private static final Logger log = LoggerFactory.getLogger(WalletReconciliation.class);

	/** 원장 합 (원장이 비어 있으면 0) */
	private static final String LEDGER_SUM = "select coalesce(sum(amount), 0) from reward_ledger where user_id = ?";

	private final JdbcTemplate jdbc;

	private final TransactionTemplate tx;

	private final Clock clock;

	WalletReconciliation(JdbcTemplate jdbc, TransactionTemplate tx, Clock clock) {
		this.jdbc = jdbc;
		this.tx = tx;
		this.clock = clock;
	}

	/**
	 * 어긋난 지갑을 먼저 찾고, 지갑마다 따로 잠근 뒤 원장 합을 다시 세서 고친다.
	 * 한 번에 고치면 쿼리 시작 시점의 합으로 그사이 들어온 지급을 덮을 수 있어서 (지급도 지갑 행을 잠근다)
	 * @return 고친 지갑 수
	 */
	public int run() {
		var candidates = jdbc.queryForList("""
				select w.user_id from user_wallets w
				left join (select user_id, sum(amount) as total from reward_ledger group by user_id) s
				  on s.user_id = w.user_id
				where w.balance <> coalesce(s.total, 0)""", Long.class);
		var fixed = new ArrayList<Long>();
		for (long userId : candidates) {
			if (Boolean.TRUE.equals(tx.execute(status -> fix(userId)))) {
				fixed.add(userId);
			}
		}
		if (!fixed.isEmpty()) {
			log.warn("별사탕 잔액을 원장 기준으로 고침 users={}", fixed);
		}
		return fixed.size();
	}

	private boolean fix(long userId) {
		int balance = jdbc.queryForObject("select balance from user_wallets where user_id = ? for update",
				Integer.class, userId);
		int total = jdbc.queryForObject(LEDGER_SUM, Integer.class, userId);
		if (balance == total) {
			return false;
		}
		jdbc.update("update user_wallets set balance = ?, version = version + 1, updated_at = ? where user_id = ?",
				total, Timestamp.from(clock.instant()), userId);
		return true;
	}

}
