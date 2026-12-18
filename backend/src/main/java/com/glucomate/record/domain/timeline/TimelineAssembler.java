package com.glucomate.record.domain.timeline;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import com.glucomate.record.domain.pairing.TimeRange;
import com.glucomate.record.domain.query.QueryRule;
import com.glucomate.record.domain.query.QueryViolation;

/**
 * 하루 타임라인 항목 고르기 · 정렬. Spring · DB에 의존하지 않는다.
 *
 * <p>
 * 하루는 사용자 타임존의 00:00 ~ 다음 날 00:00(제외)이다. 그날 공복 값은 맨 위에 따로 보여 주므로 항목에 넣지 않고, 같은 날
 * 식사의 짝에 쓰인 혈당도 그 식사 안에서만 보여 준다. 다른 날 식사의 짝에 쓰인 혈당(자정을 넘는 짝)은 측정한 날의 혈당 항목이다.
 */
public class TimelineAssembler {

	private static final Comparator<TimelineItem> ORDER = Comparator.comparing(TimelineItem::at)
		.thenComparing(TimelineItem::type)
		.thenComparingLong(TimelineItem::id);

	/** 조회 날짜 규칙: 다음 날 00:00을 만들 수 없는 마지막 날짜(+999999999-12-31)는 받지 않는다 (항목 date) */
	public List<QueryViolation> violations(LocalDate date) {
		return date.isBefore(LocalDate.MAX) ? List.of()
				: List.of(new QueryViolation("date", QueryRule.DATE_OUT_OF_RANGE));
	}

	/** 사용자 타임존의 그날 00:00 ~ 다음 날 00:00(제외) */
	public TimeRange dayRange(LocalDate date, ZoneId zone) {
		return new TimeRange(date.atStartOfDay(zone).toInstant(), date.plusDays(1).atStartOfDay(zone).toInstant());
	}

	/**
	 * @param meals 식사 (그날 밖의 식사는 빠진다)
	 * @param fastingGlucoseId 그날 공복 값으로 쓴 혈당
	 * @return 시각순, 같은 시각이면 식사 → 운동 → 혈당, 같은 종류면 ID 순서
	 */
	public List<TimelineItem> assemble(LocalDate date, ZoneId zone, List<MealEntry> meals,
			List<ExerciseEntry> exercises, List<GlucoseEntry> glucose, Optional<Long> fastingGlucoseId) {
		var day = dayRange(date, zone);
		var items = new ArrayList<TimelineItem>();
		var shownElsewhere = new HashSet<Long>();
		fastingGlucoseId.ifPresent(shownElsewhere::add);
		meals.stream().filter(meal -> day.contains(meal.eatenAt())).forEach(meal -> {
			items.add(new TimelineItem(TimelineItemType.MEAL, meal.id(), meal.eatenAt()));
			addIfPresent(shownElsewhere, meal.beforeGlucoseId());
			addIfPresent(shownElsewhere, meal.afterGlucoseId());
		});
		exercises.stream()
			.filter(exercise -> day.contains(exercise.startedAt()))
			.forEach(exercise -> items.add(new TimelineItem(TimelineItemType.EXERCISE, exercise.id(), exercise.startedAt())));
		glucose.stream()
			.filter(reading -> day.contains(reading.measuredAt()))
			.filter(reading -> !shownElsewhere.contains(reading.id()))
			.forEach(reading -> items.add(new TimelineItem(TimelineItemType.GLUCOSE, reading.id(), reading.measuredAt())));
		items.sort(ORDER);
		return List.copyOf(items);
	}

	/** '메뉴 추가' 표시: 메뉴가 없거나 공백뿐이면 참. 알림으로 기록했는지(source)와는 상관없다 */
	public static boolean needsMenu(String menuText) {
		return menuText == null || menuText.isBlank();
	}

	private static void addIfPresent(Set<Long> ids, Long id) {
		if (id != null) {
			ids.add(id);
		}
	}

}
