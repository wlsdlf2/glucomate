package com.glucomate.record.application;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.glucomate.common.error.CommonErrorCode;
import com.glucomate.common.error.ErrorCode;
import com.glucomate.common.error.GlucomateException;
import com.glucomate.common.error.GlucomateException.FieldViolation;
import com.glucomate.record.MealRecorded;
import com.glucomate.record.PostMealAlarmChanged;
import com.glucomate.record.RecordErrorCode;
import com.glucomate.record.domain.meal.MealInput;
import com.glucomate.record.domain.meal.MealRecordPolicy;
import com.glucomate.record.domain.meal.MealRule;
import com.glucomate.record.domain.meal.MealSource;
import com.glucomate.record.domain.meal.PostMealAlarmPolicy;
import com.glucomate.record.meal.MealRecord;
import com.glucomate.record.meal.MealRecordRepository;
import com.glucomate.user.UserService;

@Service
public class MealRecordService {

	/** V6의 UNIQUE(user_id, client_request_id) 제약 이름 */
	private static final String KEY_CONSTRAINT = "uq_meal_records_client_request";

	private final MealRecordRepository records;

	private final MealRecordPolicy policy;

	private final PostMealAlarmPolicy alarmPolicy;

	private final UserService userService;

	private final ApplicationEventPublisher events;

	private final Clock clock;

	private final TransactionTemplate transaction;

	MealRecordService(MealRecordRepository records, MealRecordPolicy policy, PostMealAlarmPolicy alarmPolicy,
			UserService userService, ApplicationEventPublisher events, Clock clock,
			PlatformTransactionManager transactionManager) {
		this.records = records;
		this.policy = policy;
		this.alarmPolicy = alarmPolicy;
		this.userService = userService;
		this.events = events;
		this.clock = clock;
		this.transaction = new TransactionTemplate(transactionManager);
	}

	/**
	 * 민감정보 동의가 유효하고 입력 규칙에 맞으면 저장하고 MealRecorded를, 식후 알림이 있으면
	 * PostMealAlarmChanged(순번 1)도 발행한다. 같은 clientRequestId의 기록이 있으면 같은 내용일 때 그 기록을
	 * (저장할 때의 postMealAlarmAt 그대로, created=false), 다르면 409. 같은 요청이 동시에 와서 다른 요청이 먼저
	 * 저장했으면(유니크 제약 위반) 새 트랜잭션으로 한 번 더 판단한다.
	 */
	public CreateResult<MealRecordView> create(long userId, MealCommand command) {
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

	private CreateResult<MealRecordView> createOnce(long userId, MealCommand command) {
		if (!userService.isHealthConsentActive(userId)) {
			throw new GlucomateException(RecordErrorCode.HEALTH_CONSENT_REVOKED);
		}
		var now = clock.instant();
		// DB(timestamptz)는 마이크로초까지 저장하므로 같은 정밀도로 맞춰야 재전송 비교가 맞는다
		var source = command.source() != null ? command.source() : MealSource.APP;
		var input = new MealInput(command.mealType(), micros(command.eatenAt()), command.menuText(), command.carbsG(),
				command.carbsLevel(), source, micros(command.recordedAt()));
		var violations = policy.violations(input, now);
		if (!violations.isEmpty()) {
			throw new GlucomateException(CommonErrorCode.VALIDATION_FAILED, violations.stream()
				.map(v -> new FieldViolation(v.field(), errorCodeOf(v.rule())))
				.toList());
		}
		var alarmAfter = Duration.ofMinutes(userService.postMealAlarmMinutesOf(userId));
		var alarmAt = alarmPolicy.alarmAt(input.eatenAt(), alarmAfter, now).orElse(null);
		var existing = records.findByUserIdAndClientRequestId(userId, command.clientRequestId());
		if (existing.isPresent()) {
			if (!existing.get().sameContentAs(input)) {
				throw new GlucomateException(RecordErrorCode.IDEMPOTENCY_KEY_CONFLICT);
			}
			return new CreateResult<>(viewOf(existing.get()), false);
		}
		var recordedAt = input.recordedAt() != null ? input.recordedAt() : micros(now);
		// 유니크 제약 위반을 이벤트 발행 전에 알 수 있게 바로 반영한다
		var record = records
			.saveAndFlush(MealRecord.create(userId, command.clientRequestId(), input, alarmAt, recordedAt, micros(now)));
		events.publishEvent(new MealRecorded(record.getId(), userId, record.getMealType().name(), record.getEatenAt(),
				record.getSource().name()));
		if (record.getPostMealAlarmAt() != null) {
			events.publishEvent(new PostMealAlarmChanged(record.getId(), userId, record.getPostMealAlarmAt(),
					record.getPostMealAlarmSeq()));
		}
		return new CreateResult<>(viewOf(record), true);
	}

	/** 메뉴 · 탄수화물은 API 명세에 전용 코드가 없어 VALIDATION_FAILED. 규칙을 추가하고 연결을 빠뜨리면 컴파일되지 않는다 */
	private static ErrorCode errorCodeOf(MealRule rule) {
		return switch (rule) {
			case IN_FUTURE -> RecordErrorCode.RECORDED_AT_IN_FUTURE;
			case MENU_TOO_LONG, CARBS_OUT_OF_RANGE, CARBS_BOTH_GIVEN -> CommonErrorCode.VALIDATION_FAILED;
		};
	}

	private static Instant micros(Instant instant) {
		return instant == null ? null : instant.truncatedTo(ChronoUnit.MICROS);
	}

	private static MealRecordView viewOf(MealRecord record) {
		return new MealRecordView(record.getId(), record.getMealType(), record.getEatenAt(), record.getMenuText(),
				record.getCarbsG(), record.getCarbsLevel(), record.getSource(), record.getPostMealAlarmAt());
	}

}
