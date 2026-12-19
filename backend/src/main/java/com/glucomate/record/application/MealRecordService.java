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
import com.glucomate.record.MealRecorded;
import com.glucomate.record.RecordDeleted;
import com.glucomate.record.RecordErrorCode;
import com.glucomate.record.RecordUpdated;
import com.glucomate.record.domain.meal.MealInput;
import com.glucomate.record.domain.meal.MealRecordPolicy;
import com.glucomate.record.domain.meal.MealRule;
import com.glucomate.record.domain.query.RecordCursor;
import com.glucomate.record.domain.query.RecordPage;
import com.glucomate.record.meal.MealRecord;
import com.glucomate.record.meal.MealRecordRepository;
import com.glucomate.user.UserService;

@Service
public class MealRecordService {

	/** V6의 UNIQUE(user_id, client_request_id) 제약 이름 */
	private static final String KEY_CONSTRAINT = "uq_meal_records_client_request";

	/** RecordUpdated · RecordDeleted의 기록 종류 */
	private static final String RECORD_TYPE = "MEAL";

	private final MealRecordRepository records;

	private final MealRecordPolicy policy;

	private final UserService userService;

	private final ApplicationEventPublisher events;

	private final Clock clock;

	private final IdempotentCreator creator;

	private final RecordPageReader pageReader;

	private final MealPairingService pairing;

	private final RecordWriteLock writeLock;

	private final FavoriteMenuService favoriteMenus;

	MealRecordService(MealRecordRepository records, MealRecordPolicy policy, UserService userService,
			ApplicationEventPublisher events, Clock clock, PlatformTransactionManager transactionManager,
			RecordPageReader pageReader, MealPairingService pairing, RecordWriteLock writeLock,
			FavoriteMenuService favoriteMenus) {
		this.records = records;
		this.policy = policy;
		this.userService = userService;
		this.events = events;
		this.clock = clock;
		this.creator = new IdempotentCreator(transactionManager, KEY_CONSTRAINT);
		this.pageReader = pageReader;
		this.pairing = pairing;
		this.writeLock = writeLock;
		this.favoriteMenus = favoriteMenus;
	}

	/**
	 * 민감정보 동의가 유효하고 입력 규칙에 맞으면 저장하고 MealRecorded를 발행한 뒤 짝 · 식후 알림을 계산한다. 짝이
	 * 없고 알림이 있으면 PostMealAlarmChanged(순번 1)도 발행한다. 같은 clientRequestId의 기록이 있으면 같은 내용일 때 그 기록을
	 * (저장할 때의 postMealAlarmAt 그대로, created=false), 다르면 409. 같은 요청이 동시에 와서 다른 요청이 먼저
	 * 저장했으면(유니크 제약 위반) 새 트랜잭션으로 한 번 더 판단한다.
	 */
	public CreateResult<MealRecordView> create(long userId, MealCommand command) {
		return creator.create(() -> createOnce(userId, command));
	}

	private CreateResult<MealRecordView> createOnce(long userId, MealCommand command) {
		writeLock.lock(userId);
		HealthConsent.require(userService, userId);
		var now = clock.instant();
		var input = new MealInput(command.mealType(), Micros.of(command.eatenAt()), command.menuText(), command.carbsG(),
				command.carbsLevel(), command.source(), Micros.of(command.recordedAt()));
		validate(input, now);
		var replayed = IdempotentCreator.replay(records.findByUserIdAndClientRequestId(userId, command.clientRequestId()),
				MealRecord::isDeleted, record -> record.sameContentAs(input, command.missionId()), MealRecordService::viewOf);
		if (replayed.isPresent()) {
			return replayed.get();
		}
		var recordedAt = input.recordedAt() != null ? input.recordedAt() : Micros.of(now);
		// 유니크 제약 위반을 이벤트 발행 전에 알 수 있게 바로 반영한다
		var created = MealRecord.create(userId, command.clientRequestId(), input, command.missionId(), recordedAt,
				Micros.of(now));
		favoriteMenus.link(created, Micros.of(now));
		var record = records.saveAndFlush(created);
		events.publishEvent(new MealRecorded(record.getId(), userId, record.getMealType().name(), record.getEatenAt(),
				record.getSource().name(), record.getRecordedAt(), Micros.of(now)));
		// 다시 보낸 요청은 저장된 알림 시각을 돌려주므로, 새로 저장할 때만 계산한다
		pairing.recalculate(userId, new PairingChanges().meal(record.getEatenAt()).eatenAtChanged(record.getId()));
		return new CreateResult<>(viewOf(record), true);
	}

	/** 기간 안의 삭제되지 않은 기록, 식사 시각 최신순 */
	@Transactional(readOnly = true)
	public RecordPage<MealRecordView> list(long userId, RecordQuery query) {
		return pageReader
			.read(query, (after, limit) -> after == null
					? records.findPage(userId, query.from(), query.to(), limit)
					: records.findPageAfter(userId, query.from(), query.to(), after.at(), after.id(), limit),
					record -> new RecordCursor(record.getEatenAt(), record.getId()))
			.map(MealRecordService::viewOf);
	}

	/**
	 * 민감정보 동의가 유효하고, 앱이 읽어 온 version이 지금과 같고, 입력 규칙에 맞으면 수정하고 RecordUpdated를
	 * 발행한다. 바뀐 것이 없으면 저장 · 발행하지 않는다. 고치면 바뀌기 전 · 후 식사 시각으로 짝을 다시 계산한다. 식후 알림은
	 * 짝이 있으면 없음, 짝이 풀렸거나 식사 시각이 바뀌면 지금의 프로필 알림 시간으로 다시 계산하고, 알림 상태가 바뀌었으면
	 * PostMealAlarmChanged를 한 번 발행한다. source는 바꾸지 않는다.
	 */
	@Transactional
	public MealRecordView update(long userId, long recordId, MealUpdate update) {
		writeLock.lock(userId);
		// 남의 리소스는 동의 상태와 상관없이 404가 먼저 (CLAUDE.md)
		var record = RecordEdits.found(records.findByIdAndUserIdAndDeletedAtIsNull(recordId, userId));
		HealthConsent.require(userService, userId);
		RecordEdits.requireVersion(record.getVersion(), update.version());
		var now = clock.instant();
		var input = new MealInput(update.mealType(), Micros.of(update.eatenAt()), update.menuText(), update.carbsG(),
				update.carbsLevel(), null, null);
		validate(input, now);
		if (record.sameContentAs(input, record.getMissionId())) {
			return viewOf(record);
		}
		var changes = new PairingChanges().meal(record.getEatenAt()).meal(input.eatenAt());
		if (!record.getEatenAt().equals(input.eatenAt())) {
			changes.eatenAtChanged(record.getId());
		}
		record.update(input, Micros.of(now));
		favoriteMenus.link(record, Micros.of(now));
		var saved = RecordEdits.flushed(() -> records.saveAndFlush(record));
		events.publishEvent(new RecordUpdated(RECORD_TYPE, saved.getId(), userId));
		pairing.recalculate(userId, changes);
		return viewOf(saved);
	}

	/**
	 * 삭제(soft delete)하고 RecordDeleted를 발행한다. 짝을 지우고, 알림이 있었으면 PostMealAlarmChanged(없음)도
	 * 발행한다. 순번은 남겨 두어 늦게 도착한 옛 예약 이벤트가 알림을 되살리지 못하게 한다. 이 식사가 '사이 식사'였던
	 * 앞 식사 · 그날 아침의 짝도 다시 계산한다.
	 */
	@Transactional
	public void delete(long userId, long recordId) {
		writeLock.lock(userId);
		var record = RecordEdits.found(records.findByIdAndUserIdAndDeletedAtIsNull(recordId, userId));
		record.delete(Micros.of(clock.instant()));
		RecordEdits.flushed(() -> records.saveAndFlush(record));
		events.publishEvent(new RecordDeleted(RECORD_TYPE, record.getId(), userId));
		pairing.recalculate(userId, new PairingChanges().removedMeal(record));
	}

	private void validate(MealInput input, Instant now) {
		var violations = policy.violations(input, now);
		if (!violations.isEmpty()) {
			throw new GlucomateException(CommonErrorCode.VALIDATION_FAILED, violations.stream()
				.map(v -> new FieldViolation(v.field(), errorCodeOf(v.rule())))
				.toList());
		}
	}

	/** 메뉴 · 탄수화물은 API 명세에 전용 코드가 없어 VALIDATION_FAILED. 규칙을 추가하고 연결을 빠뜨리면 컴파일되지 않는다 */
	private static ErrorCode errorCodeOf(MealRule rule) {
		return switch (rule) {
			case IN_FUTURE -> RecordErrorCode.RECORDED_AT_IN_FUTURE;
			case MENU_TOO_LONG, CARBS_OUT_OF_RANGE, CARBS_BOTH_GIVEN -> CommonErrorCode.VALIDATION_FAILED;
		};
	}


	private static MealRecordView viewOf(MealRecord record) {
		return new MealRecordView(record.getId(), record.getMealType(), record.getEatenAt(), record.getMenuText(),
				record.getCarbsG(), record.getCarbsLevel(), record.getSource(), record.getPostMealAlarmAt(),
				record.getVersion());
	}

}
