package com.glucomate.notification.application;

import java.util.List;

import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import com.glucomate.user.UserWithdrawn;

/** 탈퇴: 알림 예약 · 기록 · 설정 · 기기 토큰을 지운다. 탈퇴 트랜잭션 안에서 바로 처리한다 (실패하면 탈퇴 전체를 되돌림) */
@Component
class NotificationWithdrawalListener {

	/** 참조하는 표부터 */
	private static final List<String> PURGE = List.of(
			"delete from post_meal_alarm_schedules where user_id = :userId",
			"delete from notification_logs where user_id = :userId",
			"delete from notification_frequencies where user_id = :userId",
			"delete from notification_settings where user_id = :userId",
			"delete from comeback_checks where user_id = :userId",
			"delete from device_tokens where user_id = :userId");

	private final JdbcClient jdbc;

	NotificationWithdrawalListener(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	@EventListener
	void on(UserWithdrawn event) {
		PURGE.forEach(sql -> jdbc.sql(sql).param("userId", event.userId()).update());
	}

}
