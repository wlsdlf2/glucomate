package com.glucomate.insight.web;

import java.time.LocalDate;
import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import com.glucomate.common.security.CurrentUserId;
import com.glucomate.insight.application.InsightQueryService;
import com.glucomate.insight.application.InsightQueryService.InsightSummary;
import com.glucomate.insight.application.InsightQueryService.ProgressView;
import com.glucomate.insight.domain.InsightGroup;

@RestController
class InsightController {

	private final InsightQueryService insights;

	InsightController(InsightQueryService insights) {
		this.insights = insights;
	}

	@GetMapping("/insights")
	ItemsResponse<InsightSummary> list(@CurrentUserId Long userId) {
		return new ItemsResponse<>(insights.list(userId));
	}

	@GetMapping("/insights/progress")
	ItemsResponse<ProgressView> progress(@CurrentUserId Long userId) {
		return new ItemsResponse<>(insights.progress(userId));
	}

	@GetMapping("/insights/{id}")
	DetailResponse detail(@CurrentUserId Long userId, @PathVariable long id) {
		var detail = insights.detail(userId, id);
		var s = detail.summary();
		return new DetailResponse(s.id(), s.type(), s.subjectKey(), s.title(), s.headline(), s.sampleSize(),
				s.sampleUnit(), s.periodStart(), s.periodEnd(), s.isNew(), detail.groups());
	}

	record ItemsResponse<T>(List<T> items) {
	}

	record DetailResponse(long id, String type, String subjectKey, String title, String headline, int sampleSize,
			String sampleUnit, LocalDate periodStart, LocalDate periodEnd, boolean isNew, List<InsightGroup> groups) {
	}

}
