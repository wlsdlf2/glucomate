package com.glucomate.record.application;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.glucomate.record.domain.fasting.DailyFastingPicker;
import com.glucomate.record.domain.glucose.GlucoseContext;
import com.glucomate.record.domain.pairing.GlucoseReading;
import com.glucomate.record.domain.pairing.PairState;
import com.glucomate.record.domain.timeline.ExerciseEntry;
import com.glucomate.record.domain.timeline.GlucoseEntry;
import com.glucomate.record.domain.timeline.MealEntry;
import com.glucomate.record.domain.timeline.TimelineAssembler;
import com.glucomate.record.domain.timeline.TimelineItem;
import com.glucomate.record.exercise.ExerciseRecord;
import com.glucomate.record.exercise.ExerciseRecordRepository;
import com.glucomate.record.glucose.GlucoseRecord;
import com.glucomate.record.glucose.GlucoseRecordRepository;
import com.glucomate.record.meal.MealRecord;
import com.glucomate.record.meal.MealRecordRepository;
import com.glucomate.record.pairing.MealGlucosePairRecord;
import com.glucomate.record.pairing.MealGlucosePairRepository;
import com.glucomate.user.UserService;

/**
 * 하루 타임라인 (13번). 민감정보 동의를 철회해도 조회는 허용한다 (공복 조회와 같음).
 */
@Service
public class TimelineService {

	private final GlucoseRecordRepository glucoseRecords;

	private final MealRecordRepository mealRecords;

	private final ExerciseRecordRepository exerciseRecords;

	private final MealGlucosePairRepository pairs;

	private final MealPairingService pairing;

	private final DailyFastingPicker fastingPicker;

	private final TimelineAssembler assembler;

	private final UserService userService;

	TimelineService(GlucoseRecordRepository glucoseRecords, MealRecordRepository mealRecords,
			ExerciseRecordRepository exerciseRecords, MealGlucosePairRepository pairs, MealPairingService pairing,
			DailyFastingPicker fastingPicker, TimelineAssembler assembler, UserService userService) {
		this.glucoseRecords = glucoseRecords;
		this.mealRecords = mealRecords;
		this.exerciseRecords = exerciseRecords;
		this.pairs = pairs;
		this.pairing = pairing;
		this.fastingPicker = fastingPicker;
		this.assembler = assembler;
		this.userService = userService;
	}

	/** 사용자 타임존의 그날 공복 값과, 식사(+ 짝) · 운동 · 짝에 쓰이지 않은 혈당을 시각순으로 */
	@Transactional(readOnly = true)
	public TimelineView dayOf(long userId, LocalDate date) {
		var zone = userService.zoneOf(userId);
		var day = assembler.dayRange(date, zone);
		var meals = byId(mealRecords.findInRange(userId, day.from(), day.until()), MealRecord::getId);
		var exercises = byId(exerciseRecords.findInRange(userId, day.from(), day.until()), ExerciseRecord::getId);
		var glucose = byId(glucoseRecords.findInRange(userId, day.from(), day.until()), GlucoseRecord::getId);
		var fasting = fastingPicker.pickFor(date, fastingReadings(glucose.values()), zone);
		var pairStates = pairs.findAllById(meals.keySet())
			.stream()
			.collect(Collectors.toMap(MealGlucosePairRecord::getId, MealGlucosePairRecord::state));
		// 짝의 식전 · 식후 값은 다른 날(자정 전후)에 잰 것일 수 있어 따로 읽는다
		var pairGlucose = pairGlucose(pairStates.values(), glucose);

		var items = assembler.assemble(date, zone,
				meals.values().stream().map(meal -> mealEntryOf(meal, pairStates.get(meal.getId()))).toList(),
				exercises.values().stream().map(e -> new ExerciseEntry(e.getId(), e.getStartedAt())).toList(),
				glucose.values().stream().map(g -> new GlucoseEntry(g.getId(), g.getMeasuredAt())).toList(),
				fasting.map(GlucoseReading::id));
		var pairedMealIds = pairing.pairedMealIds(items.stream()
			.filter(item -> item.type() == com.glucomate.record.domain.timeline.TimelineItemType.GLUCOSE)
			.map(TimelineItem::id)
			.toList());

		var views = new ArrayList<TimelineView.Item>();
		for (var item : items) {
			views.add(switch (item.type()) {
				case MEAL -> mealItemOf(meals.get(item.id()), pairStates.get(item.id()), pairGlucose);
				case EXERCISE -> exerciseItemOf(exercises.get(item.id()));
				case GLUCOSE -> glucoseItemOf(glucose.get(item.id()), pairedMealIds.get(item.id()));
			});
		}
		return new TimelineView(date, zone.getId(),
				fasting.map(reading -> new TimelineView.Fasting(reading.id(), reading.valueMgDl(), reading.measuredAt()))
					.orElse(null),
				List.copyOf(views));
	}

	private Map<Long, GlucoseRecord> pairGlucose(Iterable<PairState> states, Map<Long, GlucoseRecord> dayGlucose) {
		var found = new HashMap<Long, GlucoseRecord>(dayGlucose);
		var missing = new ArrayList<Long>();
		for (var state : states) {
			for (var id : new Long[] { state.beforeGlucoseId(), state.afterGlucoseId() }) {
				if (id != null && !found.containsKey(id)) {
					missing.add(id);
				}
			}
		}
		glucoseRecords.findAllById(missing).forEach(record -> found.put(record.getId(), record));
		return found;
	}

	private static List<GlucoseReading> fastingReadings(Iterable<GlucoseRecord> records) {
		var readings = new ArrayList<GlucoseReading>();
		for (var record : records) {
			if (record.getContext() == GlucoseContext.FASTING) {
				readings.add(new GlucoseReading(record.getId(), record.getValueMgDl(), record.getMeasuredAt()));
			}
		}
		return readings;
	}

	private static MealEntry mealEntryOf(MealRecord meal, PairState pair) {
		return new MealEntry(meal.getId(), meal.getEatenAt(), pair == null ? null : pair.beforeGlucoseId(),
				pair == null ? null : pair.afterGlucoseId());
	}

	private static TimelineView.MealItem mealItemOf(MealRecord meal, PairState pair,
			Map<Long, GlucoseRecord> pairGlucose) {
		var pairView = pair == null ? null
				: new TimelineView.Pair(pointOf(pairGlucose.get(pair.beforeGlucoseId())),
						pointOf(pairGlucose.get(pair.afterGlucoseId())), pair.riseMgDl(), pair.exerciseAfterMeal(),
						pair.otherMealBetween());
		return new TimelineView.MealItem(meal.getId(), meal.getMealType(), meal.getEatenAt(), meal.getMenuText(),
				meal.getCarbsG(), meal.getCarbsLevel(), meal.getSource(), TimelineAssembler.needsMenu(meal.getMenuText()),
				pairView, meal.getVersion());
	}

	private static TimelineView.Point pointOf(GlucoseRecord record) {
		return record == null ? null
				: new TimelineView.Point(record.getId(), record.getValueMgDl(), record.getMeasuredAt());
	}

	private static TimelineView.ExerciseItem exerciseItemOf(ExerciseRecord exercise) {
		return new TimelineView.ExerciseItem(exercise.getId(), exercise.getKind(), exercise.getStartedAt(),
				exercise.getDurationMin(), exercise.getIntensity(), exercise.getVersion());
	}

	private static TimelineView.GlucoseItem glucoseItemOf(GlucoseRecord glucose, Long pairedMealId) {
		return new TimelineView.GlucoseItem(glucose.getId(), glucose.getValueMgDl(), glucose.getMeasuredAt(),
				glucose.getContext(), pairedMealId, glucose.getVersion());
	}

	private static <T> Map<Long, T> byId(List<T> records, Function<T, Long> id) {
		return records.stream()
			.collect(Collectors.toMap(id, Function.identity(), (a, b) -> a, java.util.LinkedHashMap::new));
	}

}
