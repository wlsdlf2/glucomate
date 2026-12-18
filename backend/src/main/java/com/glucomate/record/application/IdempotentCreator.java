package com.glucomate.record.application;

import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.glucomate.common.error.CommonErrorCode;
import com.glucomate.common.error.GlucomateException;
import com.glucomate.record.RecordErrorCode;

/**
 * clientRequestId 멱등 생성 흐름 (혈당 · 식사 · 운동 공통, API 명세 '멱등 키').
 *
 * <p>
 * 생성 시도는 트랜잭션 하나에서 하고, 같은 요청이 동시에 와서 다른 요청이 먼저 저장했으면(멱등 키 유니크 제약 위반) 새
 * 트랜잭션으로 한 번 더 시도한다. 실패한 트랜잭션은 롤백 예정이라 다시 쓸 수 없다. 두 번째 시도에서는 기존 기록을 찾아
 * {@link #replay}가 200 또는 409로 답한다.
 */
final class IdempotentCreator {

	private final TransactionTemplate transaction;

	private final String keyConstraint;

	/**
	 * @param keyConstraint UNIQUE(user_id, client_request_id) 제약 이름
	 */
	IdempotentCreator(PlatformTransactionManager transactionManager, String keyConstraint) {
		this.transaction = new TransactionTemplate(transactionManager);
		this.keyConstraint = keyConstraint;
	}

	<V> CreateResult<V> create(Supplier<CreateResult<V>> attempt) {
		try {
			return transaction.execute(status -> attempt.get());
		}
		catch (DataIntegrityViolationException ex) {
			if (!IdempotencyConflict.isKeyConflict(ex, keyConstraint)) {
				throw ex;
			}
			return transaction.execute(status -> attempt.get());
		}
	}

	/**
	 * 같은 clientRequestId의 기존 기록이 있으면 같은 내용일 때 그 기록(created=false), 다르면 409. 삭제한 기록이면
	 * 되살리지 않고 404. 없으면 빈 값이라 새로 저장한다.
	 */
	static <E, V> Optional<CreateResult<V>> replay(Optional<E> existing, Predicate<E> deleted,
			Predicate<E> sameContent, Function<E, V> view) {
		return existing.map(record -> {
			if (deleted.test(record)) {
				throw new GlucomateException(CommonErrorCode.NOT_FOUND);
			}
			if (!sameContent.test(record)) {
				throw new GlucomateException(RecordErrorCode.IDEMPOTENCY_KEY_CONFLICT);
			}
			return new CreateResult<>(view.apply(record), false);
		});
	}

}
