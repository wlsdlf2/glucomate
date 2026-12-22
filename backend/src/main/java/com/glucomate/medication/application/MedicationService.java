package com.glucomate.medication.application;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.glucomate.common.error.CommonErrorCode;
import com.glucomate.common.error.GlucomateException;
import com.glucomate.common.error.GlucomateException.FieldViolation;
import com.glucomate.medication.MedicationChecked;
import com.glucomate.medication.MedicationErrorCode;
import com.glucomate.medication.domain.MedicationRules;
import com.glucomate.medication.domain.ScheduleSpec;
import com.glucomate.medication.store.MedicationLock;
import com.glucomate.medication.store.MedicationLog;
import com.glucomate.medication.store.MedicationLogRepository;
import com.glucomate.medication.store.MedicationSchedule;
import com.glucomate.medication.store.MedicationScheduleRepository;
import com.glucomate.user.UserService;

/** 복약 일정 · 체크 (docs/phase4-issues.md 38번) */
@Service
@Transactional
public class MedicationService {

	/** 시점 순서 (직접 시각은 시각 순으로 맨 뒤) */
	static final Comparator<ScheduleSpec> DAY_ORDER = Comparator.comparing(ScheduleSpec::slot)
		.thenComparing(ScheduleSpec::customTime, Comparator.nullsFirst(Comparator.<LocalTime>naturalOrder()));

	private final MedicationScheduleRepository schedules;

	private final MedicationLogRepository logs;

	private final MedicationRules rules;

	private final MedicationLock lock;

	private final UserService users;

	private final ApplicationEventPublisher events;

	private final Clock clock;

	MedicationService(MedicationScheduleRepository schedules, MedicationLogRepository logs, MedicationRules rules,
			MedicationLock lock, UserService users, ApplicationEventPublisher events, Clock clock) {
		this.schedules = schedules;
		this.logs = logs;
		this.rules = rules;
		this.lock = lock;
		this.users = users;
		this.events = events;
		this.clock = clock;
	}

	public record ScheduleView(long id, ScheduleSpec spec) {
	}

	public record Created(ScheduleView schedule, boolean created) {
	}

	public record LogView(long scheduleId, ScheduleSpec spec, String status, java.time.Instant checkedAt) {
	}

	@Transactional(readOnly = true)
	public List<ScheduleView> list(long userId) {
		return active(userId).stream()
			.map(MedicationService::viewOf)
			.sorted(Comparator.comparing(ScheduleView::spec, DAY_ORDER))
			.toList();
	}

	/** 같은 자리에 같은 내용이 있으면 그 일정(created=false), 다른 내용이면 409 */
	public Created create(long userId, ScheduleSpec input) {
		var spec = valid(input);
		lock.lock(userId);
		users.requireHealthConsent(userId);
		var existing = active(userId);
		for (var schedule : existing) {
			if (schedule.spec().sameSlot(spec)) {
				if (sameContent(schedule.spec(), spec)) {
					return new Created(viewOf(schedule), false);
				}
				throw new GlucomateException(MedicationErrorCode.MEDICATION_SLOT_DUPLICATED);
			}
		}
		if (!rules.canAdd(existing.size())) {
			throw new GlucomateException(MedicationErrorCode.MEDICATION_LIMIT_EXCEEDED);
		}
		return new Created(viewOf(schedules.save(MedicationSchedule.create(userId, spec, clock.instant()))), true);
	}

	/** 별칭 · 주기 · 요일 · 시각만 바꾼다 (시점은 그대로) */
	public ScheduleView update(long userId, long id, ScheduleSpec input) {
		lock.lock(userId);
		var schedule = found(userId, id);
		users.requireHealthConsent(userId);
		var current = schedule.spec();
		var spec = valid(new ScheduleSpec(current.slot(), input.customTime(), input.labels(), input.repeat(),
				input.daysOfWeek()));
		boolean clash = active(userId).stream()
			.anyMatch(other -> !other.getId().equals(schedule.getId()) && other.spec().sameSlot(spec));
		if (clash) {
			throw new GlucomateException(MedicationErrorCode.MEDICATION_SLOT_DUPLICATED);
		}
		schedule.apply(spec, clock.instant());
		return viewOf(schedule);
	}

	public void delete(long userId, long id) {
		found(userId, id).deactivate(clock.instant());
	}

	/**
	 * 그날 해당하는 일정과 체크. 그날이 끝날 때 있던 일정(그날 지운 일정은 그날 체크했을 때만) 기준. 일정 내용은 지금 내용(고친 이력은
	 * 남기지 않음)
	 */
	@Transactional(readOnly = true)
	public List<LogView> day(long userId, LocalDate date) {
		var zone = users.zoneOf(userId);
		var dayEnd = date.plusDays(1).atStartOfDay(zone).toInstant();
		Map<Long, MedicationLog> checked = logs.findByUserIdAndScheduledDate(userId, date)
			.stream()
			.collect(Collectors.toMap(MedicationLog::getScheduleId, Function.identity()));
		return schedules.findByUserIdOrderById(userId)
			.stream()
			.filter(s -> (s.presentAtEndOf(dayEnd) || checked.containsKey(s.getId())) && s.spec().dueOn(date))
			.sorted(Comparator.comparing(MedicationSchedule::spec, DAY_ORDER))
			.map(s -> {
				var log = checked.get(s.getId());
				return new LogView(s.getId(), s.spec(), log == null ? null : log.getStatus(),
						log == null ? null : log.getCheckedAt());
			})
			.toList();
	}

	public LocalDate today(long userId) {
		return LocalDate.now(clock.withZone(users.zoneOf(userId)));
	}

	/** (일정, 날짜)로 upsert. 처음 체크한 때만 MedicationChecked */
	public LogView check(long userId, long scheduleId, LocalDate date, String status, String source) {
		var schedule = schedules.findActiveForUpdate(scheduleId, userId)
			.orElseThrow(() -> new GlucomateException(CommonErrorCode.NOT_FOUND));
		users.requireHealthConsent(userId);
		if (!rules.editable(date, today(userId))) {
			throw new GlucomateException(MedicationErrorCode.MEDICATION_DATE_NOT_EDITABLE);
		}
		if (!schedule.spec().dueOn(date)) {
			throw new GlucomateException(MedicationErrorCode.MEDICATION_NOT_DUE);
		}
		var now = clock.instant();
		var log = logs.findByScheduleIdAndScheduledDate(scheduleId, date).orElse(null);
		if (log == null) {
			log = logs.save(MedicationLog.create(scheduleId, userId, date, status, source, now));
			events.publishEvent(new MedicationChecked(userId, scheduleId, date, now));
		}
		else {
			log.change(status, source, now);
		}
		return new LogView(scheduleId, schedule.spec(), log.getStatus(), log.getCheckedAt());
	}

	private ScheduleSpec valid(ScheduleSpec input) {
		var spec = input.normalized();
		var violations = rules.validate(spec);
		if (!violations.isEmpty()) {
			throw new GlucomateException(CommonErrorCode.VALIDATION_FAILED, violations.stream()
				.map(v -> new FieldViolation(v.field(), fieldCode(v)))
				.toList());
		}
		return spec;
	}

	private static MedicationErrorCode fieldCode(MedicationRules.Violation v) {
		return switch (v.field() + ":" + v.code()) {
			case "customTime:REQUIRED" -> MedicationErrorCode.MEDICATION_TIME_REQUIRED;
			case "customTime:NOT_ALLOWED" -> MedicationErrorCode.MEDICATION_TIME_NOT_ALLOWED;
			case "daysOfWeek:REQUIRED" -> MedicationErrorCode.MEDICATION_DAYS_REQUIRED;
			case "daysOfWeek:NOT_ALLOWED" -> MedicationErrorCode.MEDICATION_DAYS_NOT_ALLOWED;
			case "daysOfWeek:ONE_DAY" -> MedicationErrorCode.MEDICATION_DAYS_ONE_DAY;
			case "labels:TOO_MANY" -> MedicationErrorCode.MEDICATION_LABELS_TOO_MANY;
			default -> MedicationErrorCode.MEDICATION_LABEL_LENGTH;
		};
	}

	private static boolean sameContent(ScheduleSpec a, ScheduleSpec b) {
		return a.normalized().equals(b.normalized());
	}

	private List<MedicationSchedule> active(long userId) {
		return schedules.findByUserIdAndActiveTrueOrderById(userId);
	}

	private MedicationSchedule found(long userId, long id) {
		return schedules.findByIdAndUserIdAndActiveTrue(id, userId)
			.orElseThrow(() -> new GlucomateException(CommonErrorCode.NOT_FOUND));
	}

	private static ScheduleView viewOf(MedicationSchedule schedule) {
		return new ScheduleView(schedule.getId(), schedule.spec());
	}

}
