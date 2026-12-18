package com.glucomate.reward.application;

import java.sql.Date;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.glucomate.common.error.CommonErrorCode;
import com.glucomate.common.error.GlucomateException;
import com.glucomate.reward.config.RewardProperties;
import com.glucomate.user.UserService;

/** 지갑 · 별사탕 내역 조회 */
@Service
public class WalletQueryService {

	/** 하루 총 상한에 세는 지급 (상한 밖: 실험 결과 · 주간 목표 · 시작 선물, 구매는 지급이 아님) */
	private static final String CAPPED = "reason not in ('MISSION_RESULT', 'WEEKLY_GOAL', 'WELCOME', 'PURCHASE')";

	private static final RowMapper<LedgerEntry> ENTRY = (rs, i) -> new LedgerEntry(rs.getLong("id"),
			rs.getInt("amount"), rs.getString("reason"), rs.getString("source_type"),
			(Long) rs.getObject("source_id"), rs.getObject("local_date", LocalDate.class),
			rs.getTimestamp("created_at").toInstant());

	private final JdbcTemplate jdbc;

	private final RewardProperties properties;

	private final UserService users;

	private final Clock clock;

	WalletQueryService(JdbcTemplate jdbc, RewardProperties properties, UserService users, Clock clock) {
		this.jdbc = jdbc;
		this.properties = properties;
		this.users = users;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public WalletView wallet(long userId) {
		var balances = jdbc.queryForList("select balance from user_wallets where user_id = ?", Integer.class, userId);
		var today = clock.instant().atZone(users.zoneOf(userId)).toLocalDate();
		int earned = jdbc.queryForObject("select coalesce(sum(amount), 0) from reward_ledger where user_id = ? "
				+ "and local_date = ? and amount > 0 and " + CAPPED, Integer.class, userId, Date.valueOf(today));
		var recent = jdbc.query("select * from reward_ledger where user_id = ? order by id desc limit ?", ENTRY,
				userId, properties.recentLimit());
		return new WalletView(balances.isEmpty() ? 0 : balances.getFirst(), earned, properties.dailyCap(), recent);
	}

	/**
	 * @param cursor 이전 쪽의 nextCursor (없으면 처음부터)
	 * @param size 없으면 glucomate.reward.ledger-page-size
	 */
	@Transactional(readOnly = true)
	public LedgerPage ledger(long userId, String cursor, Integer size) {
		int limit = size == null ? properties.ledgerPageSize() : size;
		if (limit < 1 || limit > properties.ledgerMaxPageSize()) {
			throw new GlucomateException(CommonErrorCode.VALIDATION_FAILED);
		}
		long before = parseCursor(cursor);
		var rows = jdbc.query("select * from reward_ledger where user_id = ? and id < ? order by id desc limit ?",
				ENTRY, userId, before, limit + 1);
		var items = rows.size() > limit ? rows.subList(0, limit) : rows;
		var next = rows.size() > limit ? String.valueOf(items.getLast().id()) : null;
		return new LedgerPage(List.copyOf(items), next);
	}

	private static long parseCursor(String cursor) {
		if (cursor == null || cursor.isBlank()) {
			return Long.MAX_VALUE;
		}
		try {
			return Long.parseLong(cursor);
		}
		catch (NumberFormatException e) {
			throw new GlucomateException(CommonErrorCode.VALIDATION_FAILED);
		}
	}

	public record WalletView(int balance, int earnedToday, int dailyCap, List<LedgerEntry> recent) {
	}

	public record LedgerEntry(long id, int amount, String reason, String sourceType, Long sourceId,
			LocalDate localDate, Instant createdAt) {
	}

	public record LedgerPage(List<LedgerEntry> items, String nextCursor) {
	}

}
