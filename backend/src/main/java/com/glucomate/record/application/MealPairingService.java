package com.glucomate.record.application;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.glucomate.record.MealPaired;
import com.glucomate.record.PostMealAlarmChanged;
import com.glucomate.record.domain.fasting.DailyFastingPicker;
import com.glucomate.record.domain.glucose.GlucoseContext;
import com.glucomate.record.domain.meal.MealAlarmSituation;
import com.glucomate.record.domain.meal.MealType;
import com.glucomate.record.domain.meal.PostMealAlarm;
import com.glucomate.record.domain.meal.PostMealAlarmPolicy;
import com.glucomate.record.domain.pairing.ExerciseAfterMeal;
import com.glucomate.record.domain.pairing.GlucoseReading;
import com.glucomate.record.domain.pairing.Meal;
import com.glucomate.record.domain.pairing.MealGlucosePair;
import com.glucomate.record.domain.pairing.MealGlucosePairing;
import com.glucomate.record.domain.pairing.OtherMealBetween;
import com.glucomate.record.domain.pairing.PairState;
import com.glucomate.record.domain.pairing.PairTransition;
import com.glucomate.record.domain.pairing.PairingScope;
import com.glucomate.record.domain.pairing.TimeRange;
import com.glucomate.record.exercise.ExerciseRecordRepository;
import com.glucomate.record.glucose.GlucoseRecord;
import com.glucomate.record.glucose.GlucoseRecordRepository;
import com.glucomate.record.meal.MealRecord;
import com.glucomate.record.meal.MealRecordRepository;
import com.glucomate.record.pairing.MealGlucosePairRecord;
import com.glucomate.record.pairing.MealGlucosePairRepository;
import com.glucomate.record.pairing.PairedMeal;
import com.glucomate.user.UserService;

/**
 * 식사-혈당 짝을 기록 요청 안에서 다시 계산해 meal_glucose_pairs에 저장하고, 짝 결과를 넣은 식후 알림 상태를 정한다.
 * 혈당 · 식사 · 운동 서비스가 기록을 저장한 뒤 같은 트랜잭션에서 부른다. 한 요청의 바뀐 기록을 모아 한 번 부르므로
 * PostMealAlarmChanged는 식사마다 최대 한 번 나간다.
 */
@Service
class MealPairingService {

	/** pairedMealId: 가장 늦게 먹은 식사, 같은 시각이면 ID가 큰 식사 */
	private static final Comparator<PairedMeal> LATEST_MEAL = Comparator.comparing(PairedMeal::eatenAt)
		.thenComparingLong(PairedMeal::mealRecordId);

	private final MealRecordRepository meals;

	private final GlucoseRecordRepository glucoseRecords;

	private final ExerciseRecordRepository exercises;

	private final MealGlucosePairRepository pairs;

	private final MealGlucosePairing pairing;

	private final ExerciseAfterMeal exerciseAfterMeal;

	private final OtherMealBetween otherMealBetween;

	private final PairingScope scope;

	private final DailyFastingPicker fastingPicker;

	private final PostMealAlarmPolicy alarmPolicy;

	private final UserService userService;

	private final ApplicationEventPublisher events;

	private final Clock clock;

	MealPairingService(MealRecordRepository meals, GlucoseRecordRepository glucoseRecords,
			ExerciseRecordRepository exercises, MealGlucosePairRepository pairs, MealGlucosePairing pairing,
			ExerciseAfterMeal exerciseAfterMeal, OtherMealBetween otherMealBetween, PairingScope scope,
			DailyFastingPicker fastingPicker, PostMealAlarmPolicy alarmPolicy, UserService userService,
			ApplicationEventPublisher events, Clock clock) {
		this.meals = meals;
		this.glucoseRecords = glucoseRecords;
		this.exercises = exercises;
		this.pairs = pairs;
		this.pairing = pairing;
		this.exerciseAfterMeal = exerciseAfterMeal;
		this.otherMealBetween = otherMealBetween;
		this.scope = scope;
		this.fastingPicker = fastingPicker;
		this.alarmPolicy = alarmPolicy;
		this.userService = userService;
		this.events = events;
		this.clock = clock;
	}

	/**
	 * 바뀐 기록의 영향을 받는 식사의 짝 · 식후 알림을 다시 계산한다. 짝이 새로 생기면 MealPaired를, 알림 상태가 바뀌면
	 * PostMealAlarmChanged를 발행한다.
	 */
	@Transactional
	public void recalculate(long userId, PairingChanges changes) {
		var zone = userService.zoneOf(userId);
		var affected = affectedMeals(userId, changes, zone);
		if (affected.isEmpty() && changes.removedMeals().isEmpty()) {
			return;
		}
		var stored = storedPairs(affected, changes.removedMeals());
		var now = clock.instant();
		changes.removedMeals().forEach(meal -> remove(meal, stored));
		if (affected.isEmpty()) {
			return;
		}
		var context = loadContext(userId, affected, zone);
		var alarmAfter = Duration.ofMinutes(userService.postMealAlarmMinutesOf(userId));
		for (var meal : affected) {
			var before = Optional.ofNullable(stored.get(meal.getId())).map(MealGlucosePairRecord::state);
			var transition = new PairTransition(before, context.pairOf(meal));
			save(meal, transition, stored, now);
			if (transition.newlyPaired()) {
				events.publishEvent(pairedEvent(userId, meal, transition.after().orElseThrow(), now));
			}
			var situation = new MealAlarmSituation(meal.getEatenAt(), changes.eatenAtChanged(meal),
					transition.pairedBefore(), transition.pairedNow());
			changeAlarm(meal, alarmPolicy.next(meal.alarm(), situation, alarmAfter, now));
		}
	}

	/** 이 혈당들을 식후 값으로 쓰는 식사 중 가장 늦게 먹은 식사 (혈당 ID → 식사 ID). 짝이 없는 혈당은 빠진다 */
	@Transactional(readOnly = true)
	public Map<Long, Long> pairedMealIds(Collection<Long> glucoseIds) {
		if (glucoseIds.isEmpty()) {
			return Map.of();
		}
		return pairs.findPairedMeals(glucoseIds)
			.stream()
			.collect(Collectors.groupingBy(PairedMeal::glucoseId,
					Collectors.collectingAndThen(Collectors.maxBy(LATEST_MEAL),
							latest -> latest.orElseThrow().mealRecordId())));
	}

	// 바뀐 기록의 시각마다 범위를 구해 삭제되지 않은 식사를 모은다. 공복 값 · 같은 날 식사가 바뀌면 그날 아침만
	private List<MealRecord> affectedMeals(long userId, PairingChanges changes, ZoneId zone) {
		var ranges = new ArrayList<TimeRange>();
		changes.glucoseTimes().forEach(at -> ranges.add(scope.mealsAffectedByGlucose(at)));
		changes.mealTimes().forEach(at -> ranges.add(scope.mealsAffectedByMeal(at)));
		changes.exerciseTimes().forEach(at -> ranges.add(scope.mealsAffectedByExercise(at)));
		var breakfastDays = new ArrayList<TimeRange>();
		changes.fastingTimes().forEach(at -> breakfastDays.add(scope.day(at, zone)));
		changes.mealTimes().forEach(at -> breakfastDays.add(scope.day(at, zone)));

		var found = new LinkedHashMap<Long, MealRecord>();
		ranges.forEach(range -> mealsIn(userId, range).forEach(meal -> found.putIfAbsent(meal.getId(), meal)));
		breakfastDays.forEach(day -> mealsIn(userId, day).stream()
			.filter(MealPairingService::isBreakfast)
			.forEach(meal -> found.putIfAbsent(meal.getId(), meal)));
		return found.values()
			.stream()
			.sorted(Comparator.comparing(MealRecord::getEatenAt).thenComparing(MealRecord::getId))
			.toList();
	}

	private List<MealRecord> mealsIn(long userId, TimeRange range) {
		return meals.findInRange(userId, range.from(), range.until());
	}

	private Map<Long, MealGlucosePairRecord> storedPairs(List<MealRecord> affected, List<MealRecord> removed) {
		var ids = new ArrayList<Long>();
		affected.forEach(meal -> ids.add(meal.getId()));
		removed.forEach(meal -> ids.add(meal.getId()));
		return pairs.findAllById(ids)
			.stream()
			.collect(Collectors.toMap(MealGlucosePairRecord::getId, Function.identity()));
	}

	// 삭제한 식사: 짝을 지우고 알림을 없앤다. 순번은 남겨 늦게 온 옛 예약 이벤트가 알림을 되살리지 못하게
	private void remove(MealRecord meal, Map<Long, MealGlucosePairRecord> stored) {
		Optional.ofNullable(stored.remove(meal.getId())).ifPresent(pairs::delete);
		changeAlarm(meal, meal.alarm().cancel());
	}

	private void save(MealRecord meal, PairTransition transition, Map<Long, MealGlucosePairRecord> stored,
			Instant now) {
		if (!transition.changed()) {
			return;
		}
		var existing = Optional.ofNullable(stored.get(meal.getId()));
		transition.after()
			.ifPresentOrElse(
					state -> existing.ifPresentOrElse(pair -> pair.apply(state, Micros.of(now)),
							() -> pairs.save(MealGlucosePairRecord.create(meal.getId(), state, Micros.of(now)))),
					() -> existing.ifPresent(pairs::delete));
	}

	private void changeAlarm(MealRecord meal, PostMealAlarm next) {
		if (next.equals(meal.alarm())) {
			return;
		}
		meal.changeAlarm(next);
		events.publishEvent(new PostMealAlarmChanged(meal.getId(), meal.getUserId(), meal.getPostMealAlarmAt(),
				meal.getPostMealAlarmSeq()));
	}

	/**
	 * 다시 계산할 식사들에 필요한 기록을 한 번에 읽는다: 식전 창 시작 ~ 식후 창 끝(식후 운동 창이 더 길면 그 끝), 아침이면
	 * 그날 전체(공복 값 · 공복과 아침 사이의 식사).
	 */
	private PairingContext loadContext(long userId, List<MealRecord> affected, ZoneId zone) {
		var policy = scope.policy();
		var afterSpan = policy.afterMax().compareTo(scope.exerciseWindow()) >= 0 ? policy.afterMax()
				: scope.exerciseWindow();
		Instant from = null;
		Instant until = null;
		for (var meal : affected) {
			var start = meal.getEatenAt().minus(policy.beforeWindow());
			var end = meal.getEatenAt().plus(afterSpan).plus(1, ChronoUnit.MICROS);
			if (isBreakfast(meal)) {
				var day = scope.day(meal.getEatenAt(), zone);
				start = earlier(start, day.from());
				end = later(end, day.until());
			}
			from = from == null ? start : earlier(from, start);
			until = until == null ? end : later(until, end);
		}
		var glucose = glucoseRecords.findInRange(userId, from, until);
		var readings = glucose.stream().map(MealPairingService::readingOf).toList();
		var fastingReadings = glucose.stream()
			.filter(record -> record.getContext() == GlucoseContext.FASTING)
			.map(MealPairingService::readingOf)
			.toList();
		var nearbyMeals = meals.findInRange(userId, from, until).stream().map(MealPairingService::mealOf).toList();
		var exerciseStarts = exercises.findStartTimes(userId, from, until);
		return new PairingContext(readings, fastingReadings, nearbyMeals, exerciseStarts, zone);
	}

	/** 한 요청에서 다시 계산하는 식사들 주변의 기록 */
	private final class PairingContext {

		private final List<GlucoseReading> readings;

		private final List<GlucoseReading> fastingReadings;

		private final List<Meal> nearbyMeals;

		private final List<Instant> exerciseStarts;

		private final ZoneId zone;

		PairingContext(List<GlucoseReading> readings, List<GlucoseReading> fastingReadings, List<Meal> nearbyMeals,
				List<Instant> exerciseStarts, ZoneId zone) {
			this.readings = readings;
			this.fastingReadings = fastingReadings;
			this.nearbyMeals = nearbyMeals;
			this.exerciseStarts = exerciseStarts;
			this.zone = zone;
		}

		Optional<PairState> pairOf(MealRecord record) {
			var meal = mealOf(record);
			var dayFasting = isBreakfast(record)
					? fastingPicker.pickFor(record.getEatenAt().atZone(zone).toLocalDate(), fastingReadings, zone)
					: Optional.<GlucoseReading>empty();
			return pairing.pair(meal, readings, dayFasting, nearbyMeals).map(pair -> stateOf(meal, pair));
		}

		private PairState stateOf(Meal meal, MealGlucosePair pair) {
			var before = pair.before() == null ? null : pair.before().id();
			return new PairState(before, pair.after().id(), pair.riseMgDl(),
					exerciseAfterMeal.exists(meal.eatenAt(), exerciseStarts),
					otherMealBetween.exists(meal, pair.after().measuredAt(), nearbyMeals));
		}

	}

	/** 짝을 완성한 식후 값의 측정 시각, 식사 · 식후 값 중 늦은 입력 시각 (보상 판정용) */
	private MealPaired pairedEvent(long userId, MealRecord meal, PairState pair, Instant now) {
		var after = glucoseRecords.findById(pair.afterGlucoseId()).orElseThrow();
		var recordedAt = meal.getRecordedAt().isAfter(after.getRecordedAt()) ? meal.getRecordedAt()
				: after.getRecordedAt();
		return new MealPaired(meal.getId(), userId, meal.getMealType().name(), meal.getEatenAt(),
				after.getMeasuredAt(), recordedAt, Micros.of(now));
	}

	private static boolean isBreakfast(MealRecord meal) {
		return meal.getMealType() == MealType.BREAKFAST;
	}

	// 식사 기록의 끼니(domain.meal.MealType)를 페어링 규칙의 끼니(domain.MealType)로. 이름이 같아 전체 이름으로 쓴다
	private static Meal mealOf(MealRecord record) {
		return new Meal(record.getId(), com.glucomate.record.domain.MealType.valueOf(record.getMealType().name()),
				record.getEatenAt());
	}

	private static GlucoseReading readingOf(GlucoseRecord record) {
		return new GlucoseReading(record.getId(), record.getValueMgDl(), record.getMeasuredAt());
	}

	private static Instant earlier(Instant a, Instant b) {
		return a.isBefore(b) ? a : b;
	}

	private static Instant later(Instant a, Instant b) {
		return a.isAfter(b) ? a : b;
	}

}
