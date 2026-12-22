package com.glucomate.mission.application;

import java.util.List;

import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import com.glucomate.user.UserWithdrawn;

/** 탈퇴: 실험과 수행한 날을 지운다. 탈퇴 트랜잭션 안에서 바로 처리한다 (실패하면 탈퇴 전체를 되돌림) */
@Component
class MissionWithdrawalListener {

	/** 참조하는 표부터 */
	private static final List<String> PURGE = List.of(
			"delete from mission_attempts where user_mission_id in (select id from user_missions where user_id = :userId)",
			"delete from user_missions where user_id = :userId");

	private final JdbcClient jdbc;

	MissionWithdrawalListener(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	@EventListener
	void on(UserWithdrawn event) {
		PURGE.forEach(sql -> jdbc.sql(sql).param("userId", event.userId()).update());
	}

}
