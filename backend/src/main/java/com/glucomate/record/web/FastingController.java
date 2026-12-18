package com.glucomate.record.web;

import java.time.LocalDate;
import java.time.OffsetDateTime;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.glucomate.common.security.CurrentUserId;
import com.glucomate.record.application.FastingDaysView;
import com.glucomate.record.application.FastingQueryService;

@RestController
class FastingController {

	private final FastingQueryService fastingQueryService;

	FastingController(FastingQueryService fastingQueryService) {
		this.fastingQueryService = fastingQueryService;
	}

	/** from · to는 사용자 타임존의 날짜, 둘 다 포함 */
	@GetMapping("/glucose-records/fasting")
	FastingDaysView daily(@CurrentUserId Long userId,
			@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
			@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
		return fastingQueryService.daily(userId, from, to);
	}

	/** 혈당 기록 화면을 열 때 측정 구분 기본값을 '공복'으로 둘지. API 명세에 없어 추가 (docs/decisions.md) */
	@GetMapping("/glucose-records/fasting-suggestion")
	FastingSuggestionResponse suggestion(@CurrentUserId Long userId,
			@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime measuredAt) {
		return new FastingSuggestionResponse(fastingQueryService.suggestsFasting(userId, measuredAt.toInstant()));
	}

	record FastingSuggestionResponse(boolean suggested) {
	}

}
