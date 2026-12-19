package com.glucomate.record.application;

import java.time.Clock;
import java.time.Instant;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;

import com.glucomate.common.error.CommonErrorCode;
import com.glucomate.common.error.ErrorCode;
import com.glucomate.common.error.GlucomateException;
import com.glucomate.common.error.GlucomateException.FieldViolation;
import com.glucomate.record.ExerciseRecorded;
import com.glucomate.record.RecordDeleted;
import com.glucomate.record.RecordErrorCode;
import com.glucomate.record.RecordUpdated;
import com.glucomate.record.domain.exercise.ExerciseInput;
import com.glucomate.record.domain.exercise.ExerciseRecordPolicy;
import com.glucomate.record.domain.exercise.ExerciseRule;
import com.glucomate.record.domain.query.RecordCursor;
import com.glucomate.record.domain.query.RecordPage;
import com.glucomate.record.exercise.ExerciseRecord;
import com.glucomate.record.exercise.ExerciseRecordRepository;
import com.glucomate.user.UserService;

@Service
public class ExerciseRecordService {

	/** V6의 UNIQUE(user_id, client_request_id) 제약 이름 */
	private static final String KEY_CONSTRAINT = "uq_exercise_records_client_request";

	/** RecordUpdated · RecordDeleted의 기록 종류 */
	private static final String RECORD_TYPE = "EXERCISE";

	private final ExerciseRecordRepository records;

	private final ExerciseRecordPolicy policy;

	private final UserService userService;

	private final ApplicationEventPublisher events;

	private final Clock clock;

	private final IdempotentCreator creator;

	private final RecordPageReader pageReader;

	private final MealPairingService pairing;

	private final RecordWriteLock writeLock;

	ExerciseRecordService(ExerciseRecordRepository records, ExerciseRecordPolicy policy, UserService userService,
			ApplicationEventPublisher events, Clock clock, PlatformTransactionManager transactionManager,
			RecordPageReader pageReader, MealPairingService pairing, RecordWriteLock writeLock) {
		this.records = records;
		this.policy = policy;
		this.userService = userService;
		this.events = events;
		this.clock = clock;
		this.creator = new IdempotentCreator(transactionManager, KEY_CONSTRAINT);
		this.pageReader = pageReader;
		this.pairing = pairing;
		this.writeLock = writeLock;
	}

	/**
	 * 민감정보 동의가 유효하고 입력 규칙에 맞으면 저장하고 ExerciseRecorded를 발행한다. 같은 clientRequestId의
	 * 기록이 있으면 같은 내용일 때 그 기록을(created=false), 다르면 409. 동시 요청은 혈당 · 식사와 같게 처리한다.
	 */
	public CreateResult<ExerciseRecordView> create(long userId, ExerciseCommand command) {
		return creator.create(() -> createOnce(userId, command));
	}

	private CreateResult<ExerciseRecordView> createOnce(long userId, ExerciseCommand command) {
		writeLock.lock(userId);
		HealthConsent.require(userService, userId);
		var now = clock.instant();
		var input = new ExerciseInput(command.kind(), Micros.of(command.startedAt()), command.durationMin(),
				command.intensity(), Micros.of(command.recordedAt()));
		validate(input, now);
		var replayed = IdempotentCreator.replay(records.findByUserIdAndClientRequestId(userId, command.clientRequestId()),
				ExerciseRecord::isDeleted, record -> record.sameContentAs(input), ExerciseRecordService::viewOf);
		if (replayed.isPresent()) {
			return replayed.get();
		}
		var recordedAt = input.recordedAt() != null ? input.recordedAt() : Micros.of(now);
		// 유니크 제약 위반을 이벤트 발행 전에 알 수 있게 바로 반영한다
		var record = records
			.saveAndFlush(ExerciseRecord.create(userId, command.clientRequestId(), input, recordedAt, Micros.of(now)));
		events.publishEvent(
				new ExerciseRecorded(record.getId(), userId, record.getStartedAt(), record.getDurationMin(),
						record.getRecordedAt(), Micros.of(now)));
		pairing.recalculate(userId, new PairingChanges().exercise(record.getStartedAt()));
		return new CreateResult<>(viewOf(record), true);
	}

	/** 기간 안의 삭제되지 않은 기록, 시작 시각 최신순 */
	@Transactional(readOnly = true)
	public RecordPage<ExerciseRecordView> list(long userId, RecordQuery query) {
		return pageReader
			.read(query, (after, limit) -> after == null
					? records.findPage(userId, query.from(), query.to(), limit)
					: records.findPageAfter(userId, query.from(), query.to(), after.at(), after.id(), limit),
					record -> new RecordCursor(record.getStartedAt(), record.getId()))
			.map(ExerciseRecordService::viewOf);
	}

	/**
	 * 민감정보 동의가 유효하고, 앱이 읽어 온 version이 지금과 같고, 입력 규칙에 맞으면 수정하고 RecordUpdated를
	 * 발행한다. 바뀐 것이 없으면 저장 · 발행하지 않는다. 고치면 바뀌기 전 · 후 시작 시각으로 식후 운동 여부를 다시 계산한다.
	 */
	@Transactional
	public ExerciseRecordView update(long userId, long recordId, ExerciseUpdate update) {
		writeLock.lock(userId);
		// 남의 리소스는 동의 상태와 상관없이 404가 먼저 (CLAUDE.md)
		var record = RecordEdits.found(records.findByIdAndUserIdAndDeletedAtIsNull(recordId, userId));
		HealthConsent.require(userService, userId);
		RecordEdits.requireVersion(record.getVersion(), update.version());
		var now = clock.instant();
		var input = new ExerciseInput(update.kind(), Micros.of(update.startedAt()), update.durationMin(),
				update.intensity(), null);
		validate(input, now);
		if (record.sameContentAs(input)) {
			return viewOf(record);
		}
		var changes = new PairingChanges().exercise(record.getStartedAt());
		record.update(input, Micros.of(now));
		var saved = RecordEdits.flushed(() -> records.saveAndFlush(record));
		events.publishEvent(new RecordUpdated(RECORD_TYPE, saved.getId(), userId));
		pairing.recalculate(userId, changes.exercise(saved.getStartedAt()));
		return viewOf(saved);
	}

	/** 삭제(soft delete)하고 RecordDeleted를 발행한 뒤 식후 운동 여부를 다시 계산한다. 남의 기록 · 이미 삭제한 기록은 404 */
	@Transactional
	public void delete(long userId, long recordId) {
		writeLock.lock(userId);
		var record = RecordEdits.found(records.findByIdAndUserIdAndDeletedAtIsNull(recordId, userId));
		record.delete(Micros.of(clock.instant()));
		RecordEdits.flushed(() -> records.saveAndFlush(record));
		events.publishEvent(new RecordDeleted(RECORD_TYPE, record.getId(), userId));
		pairing.recalculate(userId, new PairingChanges().exercise(record.getStartedAt()));
	}

	private void validate(ExerciseInput input, Instant now) {
		var violations = policy.violations(input, now);
		if (!violations.isEmpty()) {
			throw new GlucomateException(CommonErrorCode.VALIDATION_FAILED, violations.stream()
				.map(v -> new FieldViolation(v.field(), errorCodeOf(v.rule())))
				.toList());
		}
	}

	/** 운동 시간은 API 명세에 전용 코드가 없어 VALIDATION_FAILED. 규칙을 추가하고 연결을 빠뜨리면 컴파일되지 않는다 */
	private static ErrorCode errorCodeOf(ExerciseRule rule) {
		return switch (rule) {
			case IN_FUTURE -> RecordErrorCode.RECORDED_AT_IN_FUTURE;
			case DURATION_OUT_OF_RANGE -> CommonErrorCode.VALIDATION_FAILED;
		};
	}


	private static ExerciseRecordView viewOf(ExerciseRecord record) {
		return new ExerciseRecordView(record.getId(), record.getKind(), record.getStartedAt(),
				record.getDurationMin(), record.getIntensity(), record.getVersion());
	}

}
