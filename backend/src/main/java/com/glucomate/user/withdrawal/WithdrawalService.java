package com.glucomate.user.withdrawal;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.glucomate.user.UserWithdrawn;

/** 탈퇴 · 데이터 파기 (docs/phase5-issues.md 46번) */
@Service
public class WithdrawalService {

	private static final int MAX_ATTEMPTS = 3;

	private final JdbcClient jdbc;

	private final ApplicationEventPublisher events;

	private final TransactionTemplate transaction;

	WithdrawalService(JdbcClient jdbc, ApplicationEventPublisher events, PlatformTransactionManager transactionManager) {
		this.jdbc = jdbc;
		this.events = events;
		this.transaction = new TransactionTemplate(transactionManager);
	}

	/**
	 * 그 사용자의 데이터를 모두 지운다. 이미 없으면 아무것도 하지 않는다. 처리 중이던 기록 · 이벤트와 서로 기다리다(교착) 실패하면 다시
	 * 시도한다.
	 */
	public void withdraw(long userId) {
		for (int attempt = 1;; attempt++) {
			try {
				transaction.executeWithoutResult(status -> purge(userId));
				return;
			}
			catch (PessimisticLockingFailureException e) {
				if (attempt == MAX_ATTEMPTS) {
					throw e;
				}
			}
		}
	}

	private void purge(long userId) {
		// 사용자 행을 잠그면 그 사용자의 새 행(FK)은 이 트랜잭션이 끝날 때까지 기다렸다가 실패한다: 늦게 끝난 이벤트가 데이터를 다시 남기지 않게
		var found = jdbc.sql("select id from users where id = :userId for update")
			.param("userId", userId)
			.query(Long.class)
			.optional();
		if (found.isEmpty()) {
			return;
		}
		events.publishEvent(new UserWithdrawn(userId));
		delete("delete from consents where user_id = :userId", userId);
		delete("delete from user_profiles where user_id = :userId", userId);
		// 끝난 이벤트는 바로 지워지므로(completion-mode: delete) 처리 중이던 이벤트만 남아 있다
		for (var table : new String[] { "event_publication", "event_publication_archive" }) {
			delete("delete from " + table + " where serialized_event::jsonb ->> 'userId' = cast(:userId as text)", userId);
		}
		delete("delete from users where id = :userId", userId);
	}

	private void delete(String sql, long userId) {
		jdbc.sql(sql).param("userId", userId).update();
	}

}
