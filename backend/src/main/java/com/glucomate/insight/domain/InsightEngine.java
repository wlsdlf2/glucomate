package com.glucomate.insight.domain;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 인사이트 계산 (기능 명세 F-05). 기록을 받아 유형별로 최소 조건을 넘은 인사이트와, 아직 없는 유형의 진행도를 만든다. 계산은
 * 재현 가능해야 해서 AI를 쓰지 않고, 문구는 관찰 표현만 쓴다 ("~ 뒤 혈당이 가장 많이 올랐어요").
 */
public class InsightEngine {

	private static final Comparator<Group<?>> BY_VALUE_DESC = Comparator.<Group<?>>comparingInt(Group::average)
		.reversed()
		.thenComparing(Comparator.<Group<?>>comparingInt(Group::count).reversed());

	private final InsightSettings settings;

	public InsightEngine(InsightSettings settings) {
		this.settings = settings;
	}

	public InsightOutcome calculate(InsightData data) {
		var window = settings.windowFor(data.today(), data.zone());
		var calcs = List.of(carbBuckets(data, window), mealTypes(data, window), exercise(data, window),
				menus(data, window), outOfRange(data, window), fastingTrend(data), dinnerFasting(data, window));
		var results = new ArrayList<InsightResult>();
		var progress = new ArrayList<InsightProgress>();
		for (var calc : calcs) {
			if (calc.results().isEmpty()) {
				progress.add(calc.progress());
			}
			results.addAll(calc.results());
		}
		return new InsightOutcome(List.copyOf(results), List.copyOf(progress));
	}

	// I-01: 탄수 구간별 평균 상승폭, 최소 표본을 넘은 구간이 2개 이상
	private Calc carbBuckets(InsightData data, InsightWindow window) {
		var groups = groupRises(data, m -> settings.carbBucketOf(m.carbsLevel(), m.carbsG()));
		var ordered = orderedBy(groups, List.of(CarbsLevel.values()));
		var qualified = ordered.stream().filter(g -> g.count() >= settings.minCarbBucket()).toList();
		var progress = InsightProgress.of(InsightType.I01,
				twoSmallestDeficits(List.of(CarbsLevel.values()), groups, settings.minCarbBucket()));
		if (qualified.size() < 2) {
			return Calc.none(progress);
		}
		var top = qualified.stream().sorted(BY_VALUE_DESC).findFirst().orElseThrow();
		return Calc.of(result(InsightType.I01, "CARBS", "지난 기록에서는 " + top.key().phrase() + " 식사 뒤 혈당이 가장 많이 올랐어요",
				window, qualified.stream().map(g -> g.toGroup(g.key().name(), g.key().label())).toList()));
	}

	// I-02: 끼니별(아침 · 점심 · 저녁) 평균 상승폭, 최소 표본을 넘은 끼니가 2개 이상
	private Calc mealTypes(InsightData data, InsightWindow window) {
		var kinds = List.of(MealKind.BREAKFAST, MealKind.LUNCH, MealKind.DINNER);
		var groups = groupRises(data,
				m -> m.mealType() == MealKind.SNACK ? Optional.empty() : Optional.of(m.mealType()));
		var qualified = orderedBy(groups, kinds).stream().filter(g -> g.count() >= settings.minMealType()).toList();
		var progress = InsightProgress.of(InsightType.I02, twoSmallestDeficits(kinds, groups, settings.minMealType()));
		if (qualified.size() < 2) {
			return Calc.none(progress);
		}
		var top = qualified.stream().sorted(BY_VALUE_DESC).findFirst().orElseThrow();
		return Calc.of(result(InsightType.I02, "MEAL_TYPE", "지난 기록에서는 " + top.key().label() + " 뒤 혈당이 가장 많이 올랐어요",
				window, qualified.stream().map(g -> g.toGroup(g.key().name(), g.key().label())).toList()));
	}

	// I-03: 식후 2시간 안 운동 있음 vs 없음, 각 그룹 최소 표본
	private Calc exercise(InsightData data, InsightWindow window) {
		var groups = groupRises(data, m -> Optional.of(m.exerciseAfterMeal()));
		var with = groups.getOrDefault(true, Group.empty(true));
		var without = groups.getOrDefault(false, Group.empty(false));
		int min = settings.minExerciseGroup();
		var progress = InsightProgress.of(InsightType.I03, deficit(with.count(), min) + deficit(without.count(), min));
		if (with.count() < min || without.count() < min) {
			return Calc.none(progress);
		}
		int diff = without.average() - with.average();
		String headline = diff > 0 ? "식후에 운동한 날, 2시간 뒤 혈당이 평균 " + diff + " 덜 올랐어요"
				: diff < 0 ? "식후에 운동한 날, 2시간 뒤 혈당이 평균 " + (-diff) + " 더 올랐어요"
						: "식후에 운동한 날과 안 한 날, 2시간 뒤 혈당이 오른 정도가 비슷했어요";
		return Calc.of(result(InsightType.I03, "EXERCISE", headline, window,
				List.of(with.toGroup("WITH_EXERCISE", "운동함"), without.toGroup("WITHOUT_EXERCISE", "운동 안 함"))));
	}

	// I-04: 즐겨찾기 메뉴별 평균 상승폭, 최소 표본을 넘은 메뉴가 1개 이상
	private Calc menus(InsightData data, InsightWindow window) {
		var names = new LinkedHashMap<Long, String>();
		for (var meal : data.meals()) {
			if (meal.menuId() != null && window.contains(meal.eatenAt())) {
				names.put(meal.menuId(), meal.menuName());
			}
		}
		var groups = groupRises(data, m -> Optional.ofNullable(m.menuId()));
		var qualified = groups.values()
			.stream()
			.filter(g -> g.count() >= settings.minMenu())
			.sorted(BY_VALUE_DESC.thenComparing(g -> (Long) g.key()))
			.toList();
		if (qualified.isEmpty()) {
			var most = groups.values()
				.stream()
				.max(Comparator.<Group<Long>>comparingInt(Group::count).thenComparing(Group::key, Comparator.reverseOrder()));
			return Calc.none(most
				.map(g -> new InsightProgress(InsightType.I04, deficit(g.count(), settings.minMenu()), names.get(g.key()),
						g.count()))
				.orElse(InsightProgress.of(InsightType.I04, settings.minMenu())));
		}
		var top = qualified.getFirst();
		String headline = qualified.size() == 1
				? names.get(top.key()) + " 먹은 뒤 혈당이 평균 " + top.average() + " 올랐어요"
				: "자주 먹는 메뉴 중 " + names.get(top.key()) + " 뒤 혈당이 가장 많이 올랐어요";
		return Calc.of(result(InsightType.I04, "MENU", headline, window,
				qualified.stream().map(g -> g.toGroup("MENU:" + g.key(), names.get(g.key()))).toList()));
	}

	// I-05: 시간대별 목표 범위 밖 비율, 총 측정 최소 표본
	private Calc outOfRange(InsightData data, InsightWindow window) {
		var readings = data.readings().stream().filter(r -> window.contains(r.measuredAt())).toList();
		var progress = InsightProgress.of(InsightType.I05, deficit(readings.size(), settings.minOutOfRange()));
		if (readings.size() < settings.minOutOfRange()) {
			return Calc.none(progress);
		}
		var slots = TimeSlot.values();
		int[] total = new int[slots.length];
		int[] out = new int[slots.length];
		for (var reading : readings) {
			int slot = slotOf(reading.measuredAt().atZone(data.zone()).getHour());
			total[slot]++;
			if (outOfRange(reading, data.targets())) {
				out[slot]++;
			}
		}
		var groups = new ArrayList<InsightGroup>();
		int best = -1;
		for (int i = 0; i < slots.length; i++) {
			int percent = total[i] == 0 ? 0 : Math.round(out[i] * 100f / total[i]);
			groups.add(new InsightGroup(slots[i].name(), slots[i].label(), percent, total[i]));
			if (percent > 0 && (best < 0 || percent > groups.get(best).value()
					|| (percent == groups.get(best).value() && total[i] > groups.get(best).count()))) {
				best = i;
			}
		}
		String headline = best < 0 ? "최근 측정값이 모두 목표 범위 안이었어요"
				: slots[best].label() + "에 잰 값이 목표 범위 밖인 경우가 가장 많았어요";
		return Calc.of(new InsightResult(InsightType.I05, "TIME_SLOT", headline, readings.size(), window.firstDay(),
				window.lastDay(), List.copyOf(groups)));
	}

	// I-06: 최근 n일 공복 평균 vs 그 전 n일, 각 기간 최소 표본
	private Calc fastingTrend(InsightData data) {
		var today = data.today();
		int n = settings.fastingPeriodDays();
		var recent = data.fastingDays().stream().filter(d -> between(d.date(), today.minusDays(n - 1L), today)).toList();
		var previous = data.fastingDays()
			.stream()
			.filter(d -> between(d.date(), today.minusDays(2L * n - 1), today.minusDays(n)))
			.toList();
		int min = settings.minFastingPeriod();
		var progress = InsightProgress.of(InsightType.I06, deficit(recent.size(), min) + deficit(previous.size(), min));
		if (recent.size() < min || previous.size() < min) {
			return Calc.none(progress);
		}
		int recentAvg = average(recent.stream().map(FastingSample::valueMgDl).toList());
		int previousAvg = average(previous.stream().map(FastingSample::valueMgDl).toList());
		var targets = data.targets();
		long inRange = recent.stream()
			.filter(d -> d.valueMgDl() >= targets.fastingMin() && d.valueMgDl() <= targets.fastingMax())
			.count();
		int diff = recentAvg - previousAvg;
		String recentLabel = "최근 " + n + "일";
		String previousLabel = "그 전 " + n + "일";
		String headline = diff < 0 ? recentLabel + " 공복 평균은 " + previousLabel + "보다 " + (-diff) + " 낮아요"
				: diff > 0 ? recentLabel + " 공복 평균은 " + previousLabel + "보다 " + diff + " 높아요"
						: recentLabel + " 공복 평균은 " + previousLabel + "과 같아요";
		return Calc.of(new InsightResult(InsightType.I06, "FASTING_TREND", headline, recent.size() + previous.size(),
				today.minusDays(2L * n - 1), today,
				List.of(new InsightGroup("RECENT", recentLabel, recentAvg, recent.size()),
						new InsightGroup("PREVIOUS", previousLabel, previousAvg, previous.size()),
						new InsightGroup("RECENT_IN_RANGE_PERCENT", recentLabel + " 목표 범위 안",
								Math.round(inRange * 100f / recent.size()), recent.size()))));
	}

	// I-07: 전날 저녁의 시각 · 탄수별 다음 날 공복 평균, 그룹당 최소 표본
	private Calc dinnerFasting(InsightData data, InsightWindow window) {
		var fastingByDate = data.fastingDays()
			.stream()
			.collect(Collectors.toMap(FastingSample::date, FastingSample::valueMgDl, (a, b) -> a));
		// 날짜마다 가장 늦은 저녁
		var dinners = data.meals()
			.stream()
			.filter(m -> m.mealType() == MealKind.DINNER && window.contains(m.eatenAt()))
			.collect(Collectors.toMap(m -> m.eatenAt().atZone(data.zone()).toLocalDate(), Function.identity(),
					(a, b) -> a.eatenAt().isAfter(b.eatenAt()) ? a : b));
		var early = new ArrayList<Integer>();
		var late = new ArrayList<Integer>();
		var high = new ArrayList<Integer>();
		var lowMedium = new ArrayList<Integer>();
		dinners.forEach((date, dinner) -> {
			var next = fastingByDate.get(date.plusDays(1));
			if (next == null) {
				return;
			}
			(dinner.eatenAt().atZone(data.zone()).getHour() < settings.dinnerCutoffHour() ? early : late).add(next);
			settings.carbBucketOf(dinner.carbsLevel(), dinner.carbsG())
				.ifPresent(bucket -> (bucket == CarbsLevel.HIGH ? high : lowMedium).add(next));
		});
		int min = settings.minDinnerFasting();
		var progress = InsightProgress.of(InsightType.I07, Math.min(deficit(early.size(), min) + deficit(late.size(), min),
				deficit(high.size(), min) + deficit(lowMedium.size(), min)));
		var results = new ArrayList<InsightResult>();
		String cutoff = settings.dinnerCutoffHour() + "시";
		if (early.size() >= min && late.size() >= min) {
			int diff = average(late) - average(early);
			String headline = diff > 0 ? "저녁을 " + cutoff + " 전에 먹은 다음 날, 공복이 평균 " + diff + " 낮았어요"
					: diff < 0 ? "저녁을 " + cutoff + " 전에 먹은 다음 날, 공복이 평균 " + (-diff) + " 높았어요"
							: "저녁을 먹은 시각에 따라 다음 날 공복이 비슷했어요";
			results.add(new InsightResult(InsightType.I07, "DINNER_TIME", headline, early.size() + late.size(),
					window.firstDay(), window.lastDay(),
					List.of(new InsightGroup("BEFORE_CUTOFF", cutoff + " 전", average(early), early.size()),
							new InsightGroup("AFTER_CUTOFF", cutoff + " 이후", average(late), late.size()))));
		}
		if (high.size() >= min && lowMedium.size() >= min) {
			int diff = average(high) - average(lowMedium);
			String headline = diff > 0 ? "저녁 탄수화물이 많았던 다음 날, 공복이 평균 " + diff + " 높았어요"
					: diff < 0 ? "저녁 탄수화물이 많았던 다음 날, 공복이 평균 " + (-diff) + " 낮았어요"
							: "저녁 탄수화물 양에 따라 다음 날 공복이 비슷했어요";
			results.add(new InsightResult(InsightType.I07, "DINNER_CARBS", headline, high.size() + lowMedium.size(),
					window.firstDay(), window.lastDay(),
					List.of(new InsightGroup("CARBS_HIGH", "많이", average(high), high.size()),
							new InsightGroup("CARBS_LOW_MEDIUM", "적게 · 보통", average(lowMedium), lowMedium.size()))));
		}
		return new Calc(List.copyOf(results), progress);
	}

	/** 기간 안 식전 · 식후가 모두 있는 짝을 key로 묶은 상승폭 */
	private <K> Map<K, Group<K>> groupRises(InsightData data, Function<MealSample, Optional<K>> keyOf) {
		var window = settings.windowFor(data.today(), data.zone());
		var values = new LinkedHashMap<K, List<Integer>>();
		for (var meal : data.meals()) {
			if (!meal.hasRise() || !window.contains(meal.eatenAt())) {
				continue;
			}
			keyOf.apply(meal).ifPresent(key -> values.computeIfAbsent(key, k -> new ArrayList<>()).add(meal.riseMgDl()));
		}
		var groups = new LinkedHashMap<K, Group<K>>();
		values.forEach((key, list) -> groups.put(key, new Group<>(key, average(list), list.size())));
		return groups;
	}

	private static <K> List<Group<K>> orderedBy(Map<K, Group<K>> groups, List<K> order) {
		return order.stream().filter(groups::containsKey).map(groups::get).toList();
	}

	/** 그룹 중 모자란 수가 가장 적은 둘의 합 (비교형이 열리기까지) */
	private static <K> int twoSmallestDeficits(List<K> keys, Map<K, Group<K>> groups, int min) {
		return keys.stream()
			.map(k -> deficit(groups.containsKey(k) ? groups.get(k).count() : 0, min))
			.sorted()
			.limit(2)
			.mapToInt(Integer::intValue)
			.sum();
	}

	private int slotOf(int hour) {
		var starts = settings.slotStartHours();
		int slot = 0;
		for (int i = 0; i < starts.size(); i++) {
			if (hour >= starts.get(i)) {
				slot = i;
			}
		}
		return slot;
	}

	/** 공복 · 식전 측정은 공복 목표, 나머지는 식후 목표 (docs/decisions.md) */
	private static boolean outOfRange(GlucoseSample reading, TargetRanges targets) {
		boolean fastingTarget = reading.context().usesFastingTarget();
		int min = fastingTarget ? targets.fastingMin() : targets.postMealMin();
		int max = fastingTarget ? targets.fastingMax() : targets.postMealMax();
		return reading.valueMgDl() < min || reading.valueMgDl() > max;
	}

	private static boolean between(LocalDate date, LocalDate first, LocalDate last) {
		return !date.isBefore(first) && !date.isAfter(last);
	}

	private static int deficit(int count, int min) {
		return Math.max(0, min - count);
	}

	/** 반올림한 정수 평균 */
	private static int average(List<Integer> values) {
		return (int) Math.round(values.stream().mapToInt(Integer::intValue).average().orElse(0));
	}

	private static InsightResult result(InsightType type, String subject, String headline, InsightWindow window,
			List<InsightGroup> groups) {
		return new InsightResult(type, subject, headline, groups.stream().mapToInt(InsightGroup::count).sum(),
				window.firstDay(), window.lastDay(), groups);
	}

	private record Group<K>(K key, int average, int count) {

		static <K> Group<K> empty(K key) {
			return new Group<>(key, 0, 0);
		}

		InsightGroup toGroup(String groupKey, String label) {
			return new InsightGroup(groupKey, label, average, count);
		}

	}

	private record Calc(List<InsightResult> results, InsightProgress progress) {

		static Calc of(InsightResult result) {
			return new Calc(List.of(result), null);
		}

		static Calc none(InsightProgress progress) {
			return new Calc(List.of(), progress);
		}

	}

	private enum TimeSlot {

		DAWN("새벽"), MORNING("오전"), AFTERNOON("오후"), EVENING("저녁");

		private final String label;

		TimeSlot(String label) {
			this.label = label;
		}

		String label() {
			return label;
		}

	}

}
