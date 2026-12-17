package com.glucomate.record.application;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.glucomate.common.error.CommonErrorCode;
import com.glucomate.common.error.GlucomateException;
import com.glucomate.common.error.GlucomateException.FieldViolation;
import com.glucomate.record.GlucoseRecorded;
import com.glucomate.record.RecordErrorCode;
import com.glucomate.record.domain.glucose.GlucoseInput;
import com.glucomate.record.domain.glucose.GlucoseRecordPolicy;
import com.glucomate.record.domain.glucose.GlucoseRule;
import com.glucomate.record.domain.glucose.SafetyNoticePolicy;
import com.glucomate.record.glucose.GlucoseRecord;
import com.glucomate.record.glucose.GlucoseRecordRepository;
import com.glucomate.user.UserService;

@Service
public class GlucoseRecordService {

	/** V5의 UNIQUE(user_id, client_request_id) 제약 이름 */
	private static final String KEY_CONSTRAINT = "uq_glucose_records_client_request";

	private final GlucoseRecordRepository records;

	private final GlucoseRecordPolicy policy;

	private final SafetyNoticePolicy safetyNoticePolicy;

	private final UserService userService;

	private final ApplicationEventPublisher events;

	private final Clock clock;

	private final TransactionTemplate transaction;

	GlucoseRecordService(GlucoseRecordRepository records, GlucoseRecordPolicy policy,
			SafetyNoticePolicy safetyNoticePolicy, UserService userService, ApplicationEventPublisher events,
			Clock clock, PlatformTransactionManager transactionManager) {
		this.records = records;
		this.policy = policy;
		this.safetyNoticePolicy = safetyNoticePolicy;
		this.userService = userService;
		this.events = events;
		this.clock = clock;
		this.transaction = new TransactionTemplate(transactionManager);
	}

	/**
	 * 민감정보 동의가 유효하고 입력 규칙에 맞으면 저장하고 GlucoseRecorded를 발행한다.
	 * 같은 clientRequestId의 기록이 있으면 같은 내용일 때 그 기록을(created=false), 다르면 409.
	 * 같은 요청이 동시에 와서 다른 요청이 먼저 저장했으면(유니크 제약 위반) 새 트랜잭션으로 한 번 더 판단한다.
	 * 실패한 트랜잭션은 롤백 예정이라 다시 쓸 수 없다.
	 */
	public CreateResult<GlucoseRecordView> create(long userId, GlucoseCommand command) {
		try {
			return transaction.execute(status -> createOnce(userId, command));
		}
		catch (DataIntegrityViolationException ex) {
			if (!IdempotencyConflict.isKeyConflict(ex, KEY_CONSTRAINT)) {
				throw ex;
			}
			return transaction.execute(status -> createOnce(userId, command));
		}
	}

	private CreateResult<GlucoseRecordView> createOnce(long userId, GlucoseCommand command) {
		if (!userService.isHealthConsentActive(userId)) {
			throw new GlucomateException(RecordErrorCode.HEALTH_CONSENT_REVOKED);
		}
		var now = clock.instant();
		// DB(timestamptz)는 마이크로초까지 저장하므로 같은 정밀도로 맞춰야 재전송 비교가 맞는다
		var input = new GlucoseInput(command.valueMgDl(), micros(command.measuredAt()), command.context(),
				command.memo(), micros(command.recordedAt()));
		var violations = policy.violations(input, now);
		if (!violations.isEmpty()) {
			throw new GlucomateException(CommonErrorCode.VALIDATION_FAILED, violations.stream()
					.map(v -> new FieldViolation(v.field(), errorCodeOf(v.rule())))
					.toList());
		}
		var existing = records.findByUserIdAndClientRequestId(userId, command.clientRequestId());
		if (existing.isPresent()) {
			if (!existing.get().sameContentAs(input)) {
				throw new GlucomateException(RecordErrorCode.IDEMPOTENCY_KEY_CONFLICT);
			}
			return new CreateResult<>(viewOf(existing.get()), false);
		}
		var recordedAt = input.recordedAt() != null ? input.recordedAt() : micros(now);
		// 유니크 제약 위반을 이벤트 발행 전에 알 수 있게 바로 반영한다
		var record = records.saveAndFlush(
				GlucoseRecord.create(userId, command.clientRequestId(), input, recordedAt, micros(now)));
		events.publishEvent(new GlucoseRecorded(record.getId(), userId, record.getMeasuredAt(),
				record.getContext().name()));
		return new CreateResult<>(viewOf(record), true);
	}

	/** 규칙을 추가하고 연결을 빠뜨리면 switch가 컴파일되지 않는다 */
	private static RecordErrorCode errorCodeOf(GlucoseRule rule) {
		return switch (rule) {
			case VALUE_OUT_OF_RANGE -> RecordErrorCode.GLUCOSE_VALUE_OUT_OF_RANGE;
			case IN_FUTURE -> RecordErrorCode.RECORDED_AT_IN_FUTURE;
			case MEMO_TOO_LONG -> RecordErrorCode.MEMO_TOO_LONG;
		};
	}

	private static Instant micros(Instant instant) {
		return instant == null ? null : instant.truncatedTo(ChronoUnit.MICROS);
	}

	private GlucoseRecordView viewOf(GlucoseRecord record) {
		return new GlucoseRecordView(record.getId(), record.getValueMgDl(), record.getMeasuredAt(),
				record.getContext(), record.getMemo(), null,
				safetyNoticePolicy.noticeFor(record.getValueMgDl()).orElse(null));
	}

}
