package com.glucomate.record.application;

import java.util.List;

import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import com.glucomate.user.UserWithdrawn;

/** 탈퇴: 혈당 · 식사 · 운동 기록(지운 기록 포함), 짝, 자주 먹는 메뉴를 지운다. 탈퇴 트랜잭션 안에서 바로 처리한다 (실패하면 탈퇴 전체를 되돌림) */
@Component
class RecordWithdrawalListener {

	/** 참조하는 표부터 */
	private static final List<String> PURGE = List.of(
			"delete from meal_glucose_pairs where meal_record_id in (select id from meal_records where user_id = :userId)",
			"delete from meal_records where user_id = :userId",
			"delete from glucose_records where user_id = :userId",
			"delete from exercise_records where user_id = :userId",
			"delete from favorite_menus where user_id = :userId");

	private final JdbcClient jdbc;

	RecordWithdrawalListener(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	@EventListener
	void on(UserWithdrawn event) {
		PURGE.forEach(sql -> jdbc.sql(sql).param("userId", event.userId()).update());
	}

}
