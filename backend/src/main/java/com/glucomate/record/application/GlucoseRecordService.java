package com.glucomate.record.application;

import java.time.Clock;
import java.time.Instant;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;

import com.glucomate.common.error.CommonErrorCode;
import com.glucomate.common.error.GlucomateException;
import com.glucomate.common.error.GlucomateException.FieldViolation;
import com.glucomate.record.GlucoseRecorded;
import com.glucomate.record.RecordDeleted;
import com.glucomate.record.RecordErrorCode;
import com.glucomate.record.RecordUpdated;
import com.glucomate.record.domain.glucose.GlucoseInput;
import com.glucomate.record.domain.glucose.GlucoseRecordPolicy;
import com.glucomate.record.domain.glucose.GlucoseRule;
import com.glucomate.record.domain.glucose.SafetyNoticePolicy;
import com.glucomate.record.domain.query.RecordCursor;
import com.glucomate.record.domain.query.RecordPage;
import com.glucomate.record.glucose.GlucoseRecord;
import com.glucomate.record.glucose.GlucoseRecordRepository;
import com.glucomate.user.UserService;

@Service
public class GlucoseRecordService {

	/** V5의 UNIQUE(user_id, client_request_id) 제약 이름 */
	private static final String KEY_CONSTRAINT = "uq_glucose_records_client_request";

	/** RecordUpdated · RecordDeleted의 기록 종류 */
	private static final String RECORD_TYPE = "GLUCOSE";

	private final GlucoseRecordRepository records;

	private final GlucoseRecordPolicy policy;

	private final SafetyNoticePolicy safetyNoticePolicy;

	private final UserService userService;

	private final ApplicationEventPublisher events;

	private final Clock clock;

	private final IdempotentCreator creator;

	private final RecordPageReader pageReader;

	GlucoseRecordService(GlucoseRecordRepository records, GlucoseRecordPolicy policy,
			SafetyNoticePolicy safetyNoticePolicy, UserService userService, ApplicationEventPublisher events,
			Clock clock, PlatformTransactionManager transactionManager, RecordPageReader pageReader) {
		this.records = records;
		this.policy = policy;
		this.safetyNoticePolicy = safetyNoticePolicy;
		this.userService = userService;
		this.events = events;
		this.clock = clock;
		this.creator = new IdempotentCreator(transactionManager, KEY_CONSTRAINT);
		this.pageReader = pageReader;
	}

	/**
	 * 민감정보 동의가 유효하고 입력 규칙에 맞으면 저장하고 GlucoseRecorded를 발행한다.
	 * 같은 clientRequestId의 기록이 있으면 같은 내용일 때 그 기록을(created=false), 다르면 409.
	 * 같은 요청이 동시에 와서 다른 요청이 먼저 저장했으면(유니크 제약 위반) 새 트랜잭션으로 한 번 더 판단한다.
	 * 실패한 트랜잭션은 롤백 예정이라 다시 쓸 수 없다.
	 */
	public CreateResult<GlucoseRecordView> create(long userId, GlucoseCommand command) {
		return creator.create(() -> createOnce(userId, command));
	}

	private CreateResult<GlucoseRecordView> createOnce(long userId, GlucoseCommand command) {
		if (!userService.isHealthConsentActive(userId)) {
			throw new GlucomateException(RecordErrorCode.HEALTH_CONSENT_REVOKED);
		}
		var now = clock.instant();
		var input = new GlucoseInput(command.valueMgDl(), Micros.of(command.measuredAt()), command.context(),
				command.memo(), Micros.of(command.recordedAt()));
		validate(input, now);
		var replayed = IdempotentCreator.replay(records.findByUserIdAndClientRequestId(userId, command.clientRequestId()),
				GlucoseRecord::isDeleted, record -> record.sameContentAs(input), this::viewOf);
		if (replayed.isPresent()) {
			return replayed.get();
		}
		var recordedAt = input.recordedAt() != null ? input.recordedAt() : Micros.of(now);
		// 유니크 제약 위반을 이벤트 발행 전에 알 수 있게 바로 반영한다
		var record = records.saveAndFlush(
				GlucoseRecord.create(userId, command.clientRequestId(), input, recordedAt, Micros.of(now)));
		events.publishEvent(new GlucoseRecorded(record.getId(), userId, record.getMeasuredAt(),
				record.getContext().name()));
		return new CreateResult<>(viewOf(record), true);
	}

	/** 기간 안의 삭제되지 않은 기록, 측정 시각 최신순 */
	@Transactional(readOnly = true)
	public RecordPage<GlucoseRecordView> list(long userId, RecordQuery query) {
		return pageReader
			.read(query, (after, limit) -> after == null
					? records.findPage(userId, query.from(), query.to(), limit)
					: records.findPageAfter(userId, query.from(), query.to(), after.at(), after.id(), limit),
					record -> new RecordCursor(record.getMeasuredAt(), record.getId()))
			.map(this::viewOf);
	}

	/**
	 * 민감정보 동의가 유효하고, 앱이 읽어 온 version이 지금과 같고, 입력 규칙에 맞으면 수정하고 RecordUpdated를
	 * 발행한다. 바뀐 것이 없으면 저장 · 발행하지 않는다.
	 */
	@Transactional
	public GlucoseRecordView update(long userId, long recordId, GlucoseUpdate update) {
		if (!userService.isHealthConsentActive(userId)) {
			throw new GlucomateException(RecordErrorCode.HEALTH_CONSENT_REVOKED);
		}
		var record = RecordEdits.found(records.findByIdAndUserIdAndDeletedAtIsNull(recordId, userId));
		RecordEdits.requireVersion(record.getVersion(), update.version());
		var now = clock.instant();
		var input = new GlucoseInput(update.valueMgDl(), Micros.of(update.measuredAt()), update.context(),
				update.memo(), null);
		validate(input, now);
		if (record.sameContentAs(input)) {
			return viewOf(record);
		}
		record.update(input, Micros.of(now));
		var saved = RecordEdits.flushed(() -> records.saveAndFlush(record));
		events.publishEvent(new RecordUpdated(RECORD_TYPE, saved.getId(), userId));
		return viewOf(saved);
	}

	/** 삭제(soft delete)하고 RecordDeleted를 발행한다. 남의 기록 · 이미 삭제한 기록은 404 */
	@Transactional
	public void delete(long userId, long recordId) {
		var record = RecordEdits.found(records.findByIdAndUserIdAndDeletedAtIsNull(recordId, userId));
		record.delete(Micros.of(clock.instant()));
		RecordEdits.flushed(() -> records.saveAndFlush(record));
		events.publishEvent(new RecordDeleted(RECORD_TYPE, record.getId(), userId));
	}

	private void validate(GlucoseInput input, Instant now) {
		var violations = policy.violations(input, now);
		if (!violations.isEmpty()) {
			throw new GlucomateException(CommonErrorCode.VALIDATION_FAILED, violations.stream()
					.map(v -> new FieldViolation(v.field(), errorCodeOf(v.rule())))
					.toList());
		}
	}

	/** 규칙을 추가하고 연결을 빠뜨리면 switch가 컴파일되지 않는다 */
	private static RecordErrorCode errorCodeOf(GlucoseRule rule) {
		return switch (rule) {
			case VALUE_OUT_OF_RANGE -> RecordErrorCode.GLUCOSE_VALUE_OUT_OF_RANGE;
			case IN_FUTURE -> RecordErrorCode.RECORDED_AT_IN_FUTURE;
			case MEMO_TOO_LONG -> RecordErrorCode.MEMO_TOO_LONG;
		};
	}


	private GlucoseRecordView viewOf(GlucoseRecord record) {
		return new GlucoseRecordView(record.getId(), record.getValueMgDl(), record.getMeasuredAt(),
				record.getContext(), record.getMemo(), null,
				safetyNoticePolicy.noticeFor(record.getValueMgDl()).orElse(null), record.getVersion());
	}

}
