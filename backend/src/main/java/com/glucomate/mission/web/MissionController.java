package com.glucomate.mission.web;

import java.time.LocalDate;
import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.glucomate.common.security.CurrentUserId;
import com.glucomate.mission.application.MissionService;
import com.glucomate.mission.application.MissionService.DayView;
import com.glucomate.mission.application.MissionService.MealView;
import com.glucomate.mission.application.MissionService.MissionView;
import com.glucomate.mission.domain.MissionStatus;
import com.glucomate.mission.domain.Stat;

/** 실험 API (API 명세 '미션', docs/phase4-issues.md 35번) */
@RestController
class MissionController {

	private final MissionService missions;

	MissionController(MissionService missions) {
		this.missions = missions;
	}

	@GetMapping("/missions")
	ListResponse list(@CurrentUserId Long userId, @RequestParam(required = false) List<MissionStatus> status) {
		return new ListResponse(missions.list(userId, status).stream().map(MissionResponse::of).toList());
	}

	@GetMapping("/missions/{id}")
	DetailResponse detail(@CurrentUserId Long userId, @PathVariable long id) {
		var detail = missions.detail(userId, id);
		return new DetailResponse(MissionResponse.of(detail.mission()), detail.days(), detail.meals());
	}

	@PostMapping("/missions/{id}/accept")
	MissionResponse accept(@CurrentUserId Long userId, @PathVariable long id) {
		return MissionResponse.of(missions.accept(userId, id));
	}

	@PostMapping("/missions/{id}/dismiss")
	MissionResponse dismiss(@CurrentUserId Long userId, @PathVariable long id) {
		return MissionResponse.of(missions.dismiss(userId, id));
	}

	@PostMapping("/missions/{id}/retry")
	MissionResponse retry(@CurrentUserId Long userId, @PathVariable long id) {
		return MissionResponse.of(missions.retry(userId, id));
	}

	@GetMapping("/missions/{id}/result")
	ResultResponse result(@CurrentUserId Long userId, @PathVariable long id) {
		var r = missions.result(userId, id);
		return new ResultResponse(r.missionId(), r.status(), r.comparison(), r.verdict(), Average.of(r.baseline()),
				Average.of(r.result()), r.performedDays(), r.targetCount(), r.message());
	}

	record ListResponse(List<MissionResponse> items) {
	}

	record MissionResponse(long id, String templateCode, String title, String reason, String status,
			String targetMealType, String targetLabel, boolean linksMeal, String comparison, int targetCount,
			int periodDays, int successCount, LocalDate startDate, LocalDate endDate, Integer dayNumber, Average baseline,
			boolean resultChecked, Long insightId) {

		static MissionResponse of(MissionView v) {
			return new MissionResponse(v.id(), v.templateCode(), v.title(), v.reason(), v.status(), v.targetMealType(),
					v.targetLabel(), v.linksMeal(), v.comparison(), v.targetCount(), v.periodDays(), v.successCount(), v.startDate(),
					v.endDate(), v.dayNumber(), Average.of(v.baseline()), v.resultChecked(), v.insightId());
		}

	}

	record DetailResponse(MissionResponse mission, List<DayView> days, List<MealView> meals) {
	}

	/** comparison이 RISE면 상승폭 평균, FASTING이면 공복 평균 (mg/dL) */
	record Average(int averageMgDl, int sampleSize) {

		static Average of(Stat stat) {
			return stat == null ? null : new Average(stat.average(), stat.count());
		}

	}

	record ResultResponse(long missionId, String status, String comparison, String verdict, Average baseline,
			Average result, int performedDays, int targetCount, String message) {
	}

}
