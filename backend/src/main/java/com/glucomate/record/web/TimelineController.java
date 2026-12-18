package com.glucomate.record.web;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.glucomate.common.security.CurrentUserId;
import com.glucomate.record.application.TimelineService;
import com.glucomate.record.application.TimelineView;

@RestController
class TimelineController {

	private final TimelineService timelineService;

	TimelineController(TimelineService timelineService) {
		this.timelineService = timelineService;
	}

	/** date는 사용자 타임존의 날짜 */
	@GetMapping("/timeline")
	TimelineView day(@CurrentUserId Long userId,
			@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
		return timelineService.dayOf(userId, date);
	}

}
