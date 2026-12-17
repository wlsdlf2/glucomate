package com.glucomate.record.application;

import java.time.Clock;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;

import com.glucomate.common.error.CommonErrorCode;
import com.glucomate.common.error.ErrorCode;
import com.glucomate.common.error.GlucomateException;
import com.glucomate.common.error.GlucomateException.FieldViolation;
import com.glucomate.record.ExerciseRecorded;
import com.glucomate.record.RecordErrorCode;
import com.glucomate.record.domain.exercise.ExerciseInput;
import com.glucomate.record.domain.exercise.ExerciseRecordPolicy;
import com.glucomate.record.domain.exercise.ExerciseRule;
import com.glucomate.record.exercise.ExerciseRecord;
import com.glucomate.record.exercise.ExerciseRecordRepository;
import com.glucomate.user.UserService;

@Service
public class ExerciseRecordService {

	/** V6의 UNIQUE(user_id, client_request_id) 제약 이름 */
	private static final String KEY_CONSTRAINT = "uq_exercise_records_client_request";

	private final ExerciseRecordRepository records;

	private final ExerciseRecordPolicy policy;

	private final UserService userService;

	private final ApplicationEventPublisher events;

	private final Clock clock;

	private final IdempotentCreator creator;

	ExerciseRecordService(ExerciseRecordRepository records, ExerciseRecordPolicy policy, UserService userService,
			ApplicationEventPublisher events, Clock clock, PlatformTransactionManager transactionManager) {
		this.records = records;
		this.policy = policy;
		this.userService = userService;
		this.events = events;
		this.clock = clock;
		this.creator = new IdempotentCreator(transactionManager, KEY_CONSTRAINT);
	}

	/**
	 * 민감정보 동의가 유효하고 입력 규칙에 맞으면 저장하고 ExerciseRecorded를 발행한다. 같은 clientRequestId의
	 * 기록이 있으면 같은 내용일 때 그 기록을(created=false), 다르면 409. 동시 요청은 혈당 · 식사와 같게 처리한다.
	 */
	public CreateResult<ExerciseRecordView> create(long userId, ExerciseCommand command) {
		return creator.create(() -> createOnce(userId, command));
	}

	private CreateResult<ExerciseRecordView> createOnce(long userId, ExerciseCommand command) {
		if (!userService.isHealthConsentActive(userId)) {
			throw new GlucomateException(RecordErrorCode.HEALTH_CONSENT_REVOKED);
		}
		var now = clock.instant();
		var input = new ExerciseInput(command.kind(), Micros.of(command.startedAt()), command.durationMin(),
				command.intensity(), Micros.of(command.recordedAt()));
		var violations = policy.violations(input, now);
		if (!violations.isEmpty()) {
			throw new GlucomateException(CommonErrorCode.VALIDATION_FAILED, violations.stream()
				.map(v -> new FieldViolation(v.field(), errorCodeOf(v.rule())))
				.toList());
		}
		var replayed = IdempotentCreator.replay(records.findByUserIdAndClientRequestId(userId, command.clientRequestId()),
				record -> record.sameContentAs(input), ExerciseRecordService::viewOf);
		if (replayed.isPresent()) {
			return replayed.get();
		}
		var recordedAt = input.recordedAt() != null ? input.recordedAt() : Micros.of(now);
		// 유니크 제약 위반을 이벤트 발행 전에 알 수 있게 바로 반영한다
		var record = records
			.saveAndFlush(ExerciseRecord.create(userId, command.clientRequestId(), input, recordedAt, Micros.of(now)));
		events.publishEvent(
				new ExerciseRecorded(record.getId(), userId, record.getStartedAt(), record.getDurationMin()));
		return new CreateResult<>(viewOf(record), true);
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
				record.getDurationMin(), record.getIntensity());
	}

}
