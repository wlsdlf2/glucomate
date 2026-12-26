package com.glucomate.auth.application;

import java.util.List;

import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.glucomate.auth.apple.AppleGrants;
import com.glucomate.user.UserWithdrawn;

/**
 * 탈퇴: 소셜 계정 연결 · Refresh 토큰을 지운다. 탈퇴 트랜잭션 안에서 바로 처리한다 (실패하면 탈퇴 전체를 되돌림). Apple 토큰 폐기는
 * 탈퇴가 확정된 뒤에 한 번만 시도한다.
 */
@Component
class AuthWithdrawalListener {

	/** 참조하는 표부터 */
	private static final List<String> PURGE = List.of(
			"delete from refresh_tokens where user_id = :userId",
			"delete from auth_accounts where user_id = :userId");

	private final JdbcClient jdbc;

	private final AppleGrants appleGrants;

	AuthWithdrawalListener(JdbcClient jdbc, AppleGrants appleGrants) {
		this.jdbc = jdbc;
		this.appleGrants = appleGrants;
	}

	@EventListener
	void on(UserWithdrawn event) {
		var appleTokens = jdbc.sql(
				"select apple_refresh_token from auth_accounts where user_id = :userId and apple_refresh_token is not null")
				.param("userId", event.userId())
				.query(String.class)
				.list();
		if (!appleTokens.isEmpty()) {
			TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
				@Override
				public void afterCommit() {
					appleTokens.forEach(appleGrants::revoke);
				}
			});
		}
		PURGE.forEach(sql -> jdbc.sql(sql).param("userId", event.userId()).update());
	}

}
