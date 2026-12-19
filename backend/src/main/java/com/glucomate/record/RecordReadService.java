package com.glucomate.record;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.glucomate.record.domain.fasting.DailyFastingPicker;
import com.glucomate.record.domain.pairing.GlucoseReading;
import com.glucomate.record.exercise.ExerciseRecordRepository;
import com.glucomate.record.favorite.FavoriteMenu;
import com.glucomate.record.favorite.FavoriteMenuRepository;
import com.glucomate.record.glucose.GlucoseRecord;
import com.glucomate.record.glucose.GlucoseRecordRepository;
import com.glucomate.record.meal.MealRecord;
import com.glucomate.record.meal.MealRecordRepository;
import com.glucomate.record.pairing.MealGlucosePairRepository;
import com.glucomate.user.UserService;

/**
 * 다른 모듈(insight)이 읽는 기록. 다른 모듈은 record의 리포지토리 · 엔티티를 직접 쓰지 않고 이 서비스만 쓴다.
 */
@Service
public class RecordReadService {

	private final MealRecordRepository meals;

	private final MealGlucosePairRepository pairs;

	private final GlucoseRecordRepository glucoseRecords;

	private final FavoriteMenuRepository favoriteMenus;

	private final DailyFastingPicker fastingPicker;

	private final UserService userService;

	private final ExerciseRecordRepository exercises;

	RecordReadService(MealRecordRepository meals, MealGlucosePairRepository pairs,
			GlucoseRecordRepository glucoseRecords, FavoriteMenuRepository favoriteMenus,
			DailyFastingPicker fastingPicker, UserService userService, ExerciseRecordRepository exercises) {
		this.meals = meals;
		this.pairs = pairs;
		this.glucoseRecords = glucoseRecords;
		this.favoriteMenus = favoriteMenus;
		this.fastingPicker = fastingPicker;
		this.userService = userService;
		this.exercises = exercises;
	}

	/**
	 * 기간 [from, to)의 지워지지 않은 식사(식사 시각) · 그 식사의 짝 · 혈당 측정(측정 시각) · 사용자 타임존의 일별 공복 값.
	 * 일별 공복 값은 그날의 가장 이른 공복 측정이라, from · to는 사용자 타임존의 자정으로 주는 것이 맞다.
	 */
	@Transactional(readOnly = true)
	public InsightInput insightInput(long userId, Instant from, Instant to) {
		return insightInputOf(userId, from, to, meals.findInRange(userId, from, to));
	}

	private InsightInput insightInputOf(long userId, Instant from, Instant to, List<MealRecord> mealRecords) {
		var names = favoriteNames(mealRecords);
		var mealViews = mealRecords.stream()
			.map(m -> new InsightInput.Meal(m.getId(), m.getMealType().name(), m.getEatenAt(),
					m.getCarbsLevel() == null ? null : m.getCarbsLevel().name(), m.getCarbsG(), m.getFavoriteMenuId(),
					names.get(m.getFavoriteMenuId())))
			.toList();

		var pairStates = pairs.findAllById(mealRecords.stream().map(MealRecord::getId).toList());
		var glucoseIds = pairStates.stream()
			.flatMap(p -> Stream.of(p.state().beforeGlucoseId(), p.state().afterGlucoseId()))
			.filter(Objects::nonNull)
			.collect(Collectors.toSet());
		var values = glucoseValues(userId, glucoseIds);
		var pairViews = pairStates.stream()
			.filter(p -> values.containsKey(p.state().afterGlucoseId()))
			.map(p -> new InsightInput.Pair(p.getId(),
					p.state().beforeGlucoseId() == null ? null : values.get(p.state().beforeGlucoseId()),
					values.get(p.state().afterGlucoseId()), p.state().riseMgDl(), p.state().exerciseAfterMeal()))
			.toList();

		var readings = glucoseRecords.findInRange(userId, from, to);
		var readingViews = readings.stream()
			.map(r -> new InsightInput.Reading(r.getId(), r.getMeasuredAt(), r.getValueMgDl(), r.getContext().name()))
			.toList();
		var fastingReadings = glucoseRecords.findFasting(userId, from, to)
			.stream()
			.map(r -> new GlucoseReading(r.getId(), r.getValueMgDl(), r.getMeasuredAt()))
			.toList();
		var fastingDays = fastingPicker.pick(fastingReadings, userService.zoneOf(userId))
			.stream()
			.map(day -> new InsightInput.FastingDay(day.date(), day.reading().valueMgDl()))
			.toList();
		return new InsightInput(mealViews, pairViews, readingViews, fastingDays);
	}

	/**
	 * 실험 판정용: 기간 [from, to)의 지워지지 않은 식사(넣은 실험 포함) · 짝 · 혈당 · 일별 공복 값(측정 시각 · 기록 id 포함) ·
	 * 운동. 짝 · 공복 값은 인사이트와 같은 규칙.
	 */
	@Transactional(readOnly = true)
	public MissionInput missionInput(long userId, Instant from, Instant to) {
		var mealRecords = meals.findInRange(userId, from, to);
		var base = insightInputOf(userId, from, to, mealRecords);
		var byId = mealRecords.stream().collect(Collectors.toMap(MealRecord::getId, m -> m));
		var mealViews = base.meals()
			.stream()
			.map(m -> new MissionInput.Meal(m.id(), m.mealType(), m.eatenAt(), m.carbsLevel(), m.favoriteMenuId(),
					byId.get(m.id()).getMenuText(), byId.get(m.id()).getMissionId()))
			.toList();
		var fastingReadings = glucoseRecords.findFasting(userId, from, to)
			.stream()
			.map(r -> new GlucoseReading(r.getId(), r.getValueMgDl(), r.getMeasuredAt()))
			.toList();
		var fastingDays = fastingPicker.pick(fastingReadings, userService.zoneOf(userId))
			.stream()
			.map(day -> new MissionInput.FastingDay(day.date(), day.reading().valueMgDl(), day.reading().measuredAt(),
					day.reading().id()))
			.toList();
		var exerciseViews = exercises.findInRange(userId, from, to)
			.stream()
			.map(e -> new MissionInput.Exercise(e.getId(), e.getStartedAt()))
			.toList();
		return new MissionInput(mealViews, base.pairs(), base.readings(), fastingDays, exerciseViews);
	}

	/** 마지막으로 기록을 남긴 시각 (지워지지 않은 혈당 · 식사 · 운동의 작성 시각, 기록 공백 단계에 씀) */
	@Transactional(readOnly = true)
	public java.util.Optional<Instant> lastRecordedAt(long userId) {
		return java.util.stream.Stream
			.of(glucoseRecords.findLastCreatedAt(userId), meals.findLastCreatedAt(userId),
					exercises.findLastCreatedAt(userId))
			.filter(Objects::nonNull)
			.max(Instant::compareTo);
	}

	/** since 이후(포함) 시각의 지워지지 않은 기록(혈당 · 식사 · 운동)이 있는 사용자 (하루 1회 전체 재계산 대상) */
	@Transactional(readOnly = true)
	public List<Long> usersWithRecordsSince(Instant since) {
		var ids = new java.util.TreeSet<Long>();
		ids.addAll(glucoseRecords.findUserIdsMeasuredSince(since));
		ids.addAll(meals.findUserIdsEatenSince(since));
		ids.addAll(exercises.findUserIdsStartedSince(since));
		return List.copyOf(ids);
	}

	private Map<Long, String> favoriteNames(List<MealRecord> mealRecords) {
		var ids = mealRecords.stream().map(MealRecord::getFavoriteMenuId).filter(Objects::nonNull).distinct().toList();
		return favoriteMenus.findAllById(ids)
			.stream()
			.collect(Collectors.toMap(FavoriteMenu::getId, FavoriteMenu::getDisplayName));
	}

	private Map<Long, Integer> glucoseValues(long userId, Collection<Long> ids) {
		return glucoseRecords.findByIdInAndUserIdAndDeletedAtIsNull(ids, userId)
			.stream()
			.collect(Collectors.toMap(GlucoseRecord::getId, GlucoseRecord::getValueMgDl, (a, b) -> a));
	}

	/** 실험 판정에 쓰는 기록. 문자열 값은 API와 같은 코드 */
	public record MissionInput(List<Meal> meals, List<InsightInput.Pair> pairs, List<InsightInput.Reading> readings,
			List<FastingDay> fastingDays, List<Exercise> exercises) {

		/** menuText는 사용자가 적은 메뉴(실험 상세 화면용), missionId는 식사를 넣은 실험(검증 전 값), 없으면 null */
		public record Meal(long id, String mealType, Instant eatenAt, String carbsLevel, Long favoriteMenuId,
				String menuText, Long missionId) {
		}

		public record FastingDay(LocalDate date, int valueMgDl, Instant measuredAt, long recordId) {
		}

		public record Exercise(long id, Instant startedAt) {
		}

	}

	/** 인사이트 계산에 쓰는 기록. 문자열 값은 API와 같은 코드 (BREAKFAST, HIGH, FASTING …) */
	public record InsightInput(List<Meal> meals, List<Pair> pairs, List<Reading> readings,
			List<FastingDay> fastingDays) {

		/** 탄수는 정도와 g 중 최대 하나. 즐겨찾기는 메뉴가 없으면 없음 */
		public record Meal(long id, String mealType, Instant eatenAt, String carbsLevel, Integer carbsG,
				Long favoriteMenuId, String favoriteMenuName) {
		}

		/** 식후 값이 있는 짝. 식전 값 · 상승폭은 없을 수 있음 (아침은 그날 공복 값이 식전 값) */
		public record Pair(long mealId, Integer beforeMgDl, int afterMgDl, Integer riseMgDl,
				boolean exerciseAfterMeal) {
		}

		public record Reading(long id, Instant measuredAt, int valueMgDl, String context) {
		}

		public record FastingDay(LocalDate date, int valueMgDl) {
		}

	}

}
