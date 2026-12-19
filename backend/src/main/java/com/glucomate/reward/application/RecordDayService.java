package com.glucomate.reward.application;

import java.sql.Date;
import java.time.LocalDate;
import java.util.HashSet;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.glucomate.reward.domain.RewardAction;
import com.glucomate.reward.domain.RewardPolicy;
import com.glucomate.reward.domain.RewardReason;
import com.glucomate.reward.domain.WeeklyGoal;
import com.glucomate.user.UserService;

/** 기록한 날을 남기고, 그 주에 기록한 날이 기준에 닿으면 주간 목표 별사탕을 준다 (WEEKLY:2026-W51) */
@Service
class RecordDayService {

	private final JdbcTemplate jdbc;

	private final RewardPolicy policy;

	private final WeeklyGoal weeklyGoal;

	private final RewardGrantService grants;

	private final UserService users;

	RecordDayService(JdbcTemplate jdbc, RewardPolicy policy, WeeklyGoal weeklyGoal, RewardGrantService grants,
			UserService users) {
		this.jdbc = jdbc;
		this.policy = policy;
		this.weeklyGoal = weeklyGoal;
		this.grants = grants;
		this.users = users;
	}

	/**
	 * @param action 기록 행동 (종류는 상관없고 시각만 본다)
	 */
	@Transactional
	void recorded(long userId, RewardAction action) {
		if (!policy.onTime(action)) {
			return;
		}
		// 다른 날 기록이 동시에 처리돼도(오프라인 기록을 한꺼번에 보낼 때) 서로의 날을 보고 세게 한다
		grants.lockWallet(userId);
		var day = action.effectiveAt().atZone(users.zoneOf(userId)).toLocalDate();
		jdbc.update("insert into reward_record_days (user_id, local_date) values (?, ?) on conflict do nothing", userId,
				Date.valueOf(day));
		var week = WeeklyGoal.weekOf(day);
		var days = new HashSet<>(jdbc.queryForList(
				"select local_date from reward_record_days where user_id = ? and local_date between ? and ?",
				LocalDate.class, userId, Date.valueOf(week.first()), Date.valueOf(week.last())));
		if (weeklyGoal.reached(week, days)) {
			var goal = new RewardAction(RewardReason.WEEKLY_GOAL, null, action.effectiveAt(), action.recordedAt(),
					action.receivedAt());
			grants.grant(userId, goal, new RewardSource("WEEK", null, "WEEKLY:" + WeeklyGoal.weekKey(day)));
		}
	}

}
