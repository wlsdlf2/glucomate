package com.glucomate.mission.application;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.glucomate.insight.InsightReadService;
import com.glucomate.mission.domain.HourRange;
import com.glucomate.mission.domain.InsightCandidate;
import com.glucomate.mission.domain.MissionResultJudge;
import com.glucomate.mission.domain.MissionSettings;
import com.glucomate.mission.domain.MissionStatus;
import com.glucomate.mission.domain.MissionSuggester;
import com.glucomate.mission.domain.SuggestionContext;
import com.glucomate.mission.store.UserMission;
import com.glucomate.mission.store.UserMissionRepository;
import com.glucomate.user.UserService;

/**
 * 오늘(사용자 현지) 몫의 제안을 채운다: 지난날의 제안은 EXPIRED, 남은 자리만큼 새 제안 (docs/decisions.md 2026-12-19
 * '제안은 조회할 때 채움'). 사용자 잠금 안에서 부른다.
 */
@Component
class MissionSuggestions {

	private final UserMissionRepository missions;

	private final MissionSuggester suggester;

	private final MissionResultJudge resultJudge;

	private final MissionTitles titles;

	private final MissionSettings settings;

	private final MissionRecordsReader records;

	private final InsightReadService insights;

	private final UserService userService;

	private final org.springframework.context.ApplicationEventPublisher events;

	MissionSuggestions(UserMissionRepository missions, MissionSuggester suggester, MissionResultJudge resultJudge,
			MissionTitles titles, MissionSettings settings, MissionRecordsReader records, InsightReadService insights,
			UserService userService, org.springframework.context.ApplicationEventPublisher events) {
		this.missions = missions;
		this.suggester = suggester;
		this.resultJudge = resultJudge;
		this.titles = titles;
		this.settings = settings;
		this.records = records;
		this.insights = insights;
		this.userService = userService;
		this.events = events;
	}

	void expireAndFill(long userId, LocalDate today, Instant now) {
		for (var old : missions.findByUserIdAndStatusOrderById(userId, MissionStatus.SUGGESTED)) {
			if (old.getSuggestedOn().isBefore(today)) {
				old.changeStatus(MissionStatus.EXPIRED, now);
			}
		}
		var inProgress = missions.findByUserIdAndStatusOrderById(userId, MissionStatus.IN_PROGRESS)
			.stream()
			.map(UserMission::target)
			.toList();
		var suggestedToday = missions.findByUserIdAndSuggestedOn(userId, today)
			.stream()
			.map(UserMission::target)
			.toList();
		var slots = insights.timeSlots()
			.stream()
			.collect(Collectors.toMap(InsightReadService.TimeSlotView::key, s -> new HourRange(s.fromHour(), s.toHour())));
		var candidates = insights.active(userId)
			.stream()
			.map(i -> new InsightCandidate(i.id(), i.type(), i.subjectKey(), i.headline(),
					i.groups().stream().map(g -> new InsightCandidate.Group(g.key(), g.label(), g.value(), g.count())).toList()))
			.toList();
		var plans = suggester.suggest(new SuggestionContext(candidates, userService.measureFrequencyOf(userId),
				inProgress, suggestedToday, slots));
		if (plans.isEmpty()) {
			return;
		}
		var baselineRecords = records.read(userId, now.minus(Duration.ofDays(settings.baselineWindowDays())), now);
		var saved = new java.util.ArrayList<Long>();
		for (var plan : plans) {
			var baseline = resultJudge.baseline(plan.target(), baselineRecords, now);
			// 잠금 안에서는 템플릿 제목으로 저장하고, AI 다듬기는 커밋 뒤 잠금 밖에서 (MissionTitlePolisher)
			saved.add(missions.save(UserMission.suggest(userId, plan, titles.template(plan.target()), baseline, today, now))
				.getId());
		}
		if (titles.active()) {
			events.publishEvent(new MissionTitlePolisher.Requested(userId, List.copyOf(saved)));
		}
	}

}
