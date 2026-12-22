package com.glucomate.reward.application;

import java.util.List;

import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import com.glucomate.user.UserWithdrawn;

/** 탈퇴: 방 · 가진 아이템 · 별사탕 원장 · 지갑을 지운다 (기록한 때가 드러나 건강정보처럼 파기). 탈퇴 트랜잭션 안에서 바로 처리한다 (실패하면 탈퇴 전체를 되돌림) */
@Component
class RewardWithdrawalListener {

	/** 참조하는 표부터 */
	private static final List<String> PURGE = List.of(
			"delete from room_placements where user_id = :userId",
			"delete from user_items where user_id = :userId",
			"delete from reward_ledger where user_id = :userId",
			"delete from reward_record_days where user_id = :userId",
			"delete from user_wallets where user_id = :userId");

	private final JdbcClient jdbc;

	RewardWithdrawalListener(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	@EventListener
	void on(UserWithdrawn event) {
		PURGE.forEach(sql -> jdbc.sql(sql).param("userId", event.userId()).update());
	}

}
