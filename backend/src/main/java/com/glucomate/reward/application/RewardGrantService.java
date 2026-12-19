package com.glucomate.reward.application;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.glucomate.medication.MedicationReadService;
import com.glucomate.reward.domain.Grant;
import com.glucomate.reward.domain.RewardAction;
import com.glucomate.reward.domain.RewardPolicy;
import com.glucomate.reward.domain.RewardReason;
import com.glucomate.reward.domain.UserLimits;
import com.glucomate.user.UserService;

/**
 * 별사탕을 원장에 적고 지갑 잔액을 늘린다. 같은 사용자의 지급은 지갑 행을 잠가 차례로 처리한다 (동시에 와도 하루 상한을 넘지 않게).
 */
@Service
public class RewardGrantService {

	private final JdbcTemplate jdbc;

	private final RewardPolicy policy;

	private final UserService users;

	private final MedicationReadService medications;

	private final Clock clock;

	RewardGrantService(JdbcTemplate jdbc, RewardPolicy policy, UserService users, MedicationReadService medications,
			Clock clock) {
		this.jdbc = jdbc;
		this.policy = policy;
		this.users = users;
		this.medications = medications;
		this.clock = clock;
	}

	/**
	 * @return 준 별사탕 (못 주면 0, 원장에 적지 않음)
	 */
	@Transactional
	public int grant(long userId, RewardAction action, RewardSource source) {
		lockWallet(userId);
		if (alreadyGranted(userId, source.idempotencyKey())) {
			return 0;
		}
		var localDate = action.effectiveAt().atZone(users.zoneOf(userId)).toLocalDate();
		var limits = new UserLimits(UserLimits.pairMealsFor(users.measureFrequencyOf(userId).everyMeal()),
				medications.dueCountOn(userId, localDate));
		int amount = policy.amountFor(action, grantsOn(userId, localDate), limits);
		if (amount == 0) {
			return 0;
		}
		var now = Timestamp.from(clock.instant());
		jdbc.update("""
				insert into reward_ledger
				  (user_id, amount, reason, detail, source_type, source_id, idempotency_key, local_date, created_at)
				values (?, ?, ?, ?, ?, ?, ?, ?, ?)""", userId, amount, action.reason().name(), action.detail(),
				source.type(), source.id(), source.idempotencyKey(), Date.valueOf(localDate), now);
		jdbc.update("update user_wallets set balance = balance + ?, version = version + 1, updated_at = ? where user_id = ?",
				amount, now, userId);
		return amount;
	}

	/** 사용자 지갑 행을 만들고 잠근다: 같은 사용자의 지급 · 기록한 날 처리를 한 줄로 세운다 (트랜잭션 끝까지) */
	void lockWallet(long userId) {
		jdbc.update("""
				insert into user_wallets (user_id, balance, version, updated_at) values (?, 0, 0, ?)
				on conflict (user_id) do nothing""", userId, Timestamp.from(clock.instant()));
		jdbc.queryForObject("select balance from user_wallets where user_id = ? for update", Integer.class, userId);
	}

	/** 지급 사유 목록 (SQL용, enum 상수에서 만든다). 구매 등 지급이 아닌 원장 행은 상한 계산에서 뺀다 */
	private static final String GRANT_REASONS = Arrays.stream(RewardReason.values())
		.map(reason -> "'" + reason.name() + "'")
		.collect(Collectors.joining(", "));

	private boolean alreadyGranted(long userId, String key) {
		return Boolean.TRUE.equals(jdbc.queryForObject(
				"select exists(select 1 from reward_ledger where user_id = ? and idempotency_key = ?)", Boolean.class,
				userId, key));
	}

	private List<Grant> grantsOn(long userId, LocalDate date) {
		return jdbc.query("""
				select reason, detail, amount from reward_ledger
				where user_id = ? and local_date = ? and amount > 0 and reason in (""" + GRANT_REASONS + ")",
				(rs, i) -> new Grant(RewardReason.valueOf(rs.getString("reason")), rs.getString("detail"),
						rs.getInt("amount")),
				userId, Date.valueOf(date));
	}

}
