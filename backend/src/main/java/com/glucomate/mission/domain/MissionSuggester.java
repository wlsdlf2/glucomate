package com.glucomate.mission.domain;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import com.glucomate.mission.domain.InsightCandidate.Group;
import com.glucomate.user.MeasureFrequency;

/**
 * 오늘 새로 만들 실험 제안 (기능 명세 F-06 '미션 생성 규칙').
 *
 * <p>
 * 인사이트를 템플릿으로 바꿔 영향도(가장 높은 그룹 − 가장 낮은 그룹) 순으로 세우고, mg/dL 인사이트 → 비율(I-05) → 기록 습관 순으로
 * 하루 제안 수까지 채운다. 진행 중인 실험이 동시 진행 상한이면 만들지 않는다.
 */
public class MissionSuggester {

	private final MissionSettings settings;

	private final MissionCopy copy;

	public MissionSuggester(MissionSettings settings) {
		this.settings = settings;
		this.copy = new MissionCopy(settings);
	}

	public List<MissionPlan> suggest(SuggestionContext context) {
		if (context.inProgress().size() >= settings.maxConcurrent()) {
			return List.of();
		}
		int room = settings.maxSuggestionsPerDay() - context.suggestedToday().size();
		var plans = new ArrayList<MissionPlan>();
		for (var candidate : candidates(context)) {
			if (plans.size() >= room) {
				break;
			}
			var target = candidate.target();
			boolean taken = taken(target, context.inProgress()) || taken(target, context.suggestedToday())
					|| plans.stream().anyMatch(p -> p.target().sameAs(target));
			if (!taken) {
				plans.add(new MissionPlan(target, candidate.insightId(), targetCount(target, context.frequency()),
						candidate.reason()));
			}
		}
		return List.copyOf(plans);
	}

	private List<Candidate> candidates(SuggestionContext context) {
		var fromInsights = new ArrayList<Candidate>();
		for (var insight : context.insights()) {
			toCandidate(insight, context).ifPresent(fromInsights::add);
		}
		// I-02에서 M-01이 나오면 I-01의 끼니 구분 없는 M-01은 뺀다
		boolean mealSpecificM01 = fromInsights.stream()
			.anyMatch(c -> c.target().template() == MissionTemplate.M01 && c.target().mealType() != null);
		var ordered = fromInsights.stream()
			.filter(c -> !(mealSpecificM01 && c.target().template() == MissionTemplate.M01
					&& c.target().mealType() == null))
			.sorted(Comparator.comparing(Candidate::ratio)
				.thenComparing(Comparator.comparingInt(Candidate::impact).reversed()))
			.collect(Collectors.toCollection(ArrayList::new));
		var habits = context.frequency().everyMeal() ? List.of(MissionTemplate.M04, MissionTemplate.M06)
				: List.of(MissionTemplate.M06, MissionTemplate.M04);
		for (var template : habits) {
			ordered.add(new Candidate(new MissionTarget(template, null, null, null, null), null, copy.habitReason(), true,
					0));
		}
		return ordered;
	}

	private Optional<Candidate> toCandidate(InsightCandidate insight, SuggestionContext context) {
		var top = insight.groups().stream().max(Comparator.comparingInt(Group::value));
		if (top.isEmpty()) {
			return Optional.empty();
		}
		int impact = impactOf(insight.groups());
		var group = top.get();
		MissionTarget target = switch (insight.type()) {
			case "I-01" -> new MissionTarget(MissionTemplate.M01, null, null, null, null);
			case "I-02" -> new MissionTarget(MissionTemplate.M01, MealKind.valueOf(group.key()), null, null, null);
			case "I-03" -> new MissionTarget(MissionTemplate.M02, null, null, null, null);
			case "I-04" -> new MissionTarget(MissionTemplate.M03, null, group.key(), group.label(), null);
			case "I-05" -> {
				var slot = context.timeSlots().get(group.key());
				yield slot == null ? null : new MissionTarget(MissionTemplate.M05, null, group.key(), group.label(), slot);
			}
			case "I-07" -> isDinnerSubject(insight.subjectKey())
					? new MissionTarget(MissionTemplate.M07, MealKind.DINNER, insight.subjectKey(), null, null) : null;
			default -> null;
		};
		if (target == null) {
			return Optional.empty();
		}
		return Optional.of(new Candidate(target, insight.id(), insight.headline(), "I-05".equals(insight.type()), impact));
	}

	private static boolean isDinnerSubject(String subjectKey) {
		return MissionTarget.DINNER_TIME.equals(subjectKey) || MissionTarget.DINNER_CARBS.equals(subjectKey);
	}

	/** 가장 높은 그룹 − 가장 낮은 그룹, 그룹이 하나면 0 */
	private static int impactOf(List<Group> groups) {
		if (groups.size() < 2) {
			return 0;
		}
		int max = groups.stream().mapToInt(Group::value).max().orElse(0);
		int min = groups.stream().mapToInt(Group::value).min().orElse(0);
		return max - min;
	}

	private int targetCount(MissionTarget target, MeasureFrequency frequency) {
		if (target.template().measuring() && frequency == MeasureFrequency.LESS_THAN_DAILY) {
			return settings.lowFrequencyTargetCount();
		}
		return settings.defaultTargetCount();
	}

	private static boolean taken(MissionTarget target, List<MissionTarget> existing) {
		return existing.stream().anyMatch(target::sameAs);
	}

	/**
	 * @param ratio 비율 인사이트(I-05) 또는 기록 습관: mg/dL 인사이트 뒤에 선다
	 */
	private record Candidate(MissionTarget target, Long insightId, String reason, boolean ratio, int impact) {
	}

}
