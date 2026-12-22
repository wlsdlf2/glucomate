package com.glucomate.notification.web;

import java.time.LocalDate;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.glucomate.common.security.CurrentUserId;
import com.glucomate.notification.application.ComebackService;

@RestController
class ComebackController {

	private final ComebackService comebacks;

	ComebackController(ComebackService comebacks) {
		this.comebacks = comebacks;
	}

	/** 앱을 열 때: due면 복귀 환영 화면을 보인다 */
	@GetMapping("/comeback")
	ComebackResponse comeback(@CurrentUserId Long userId) {
		var comeback = comebacks.of(userId);
		return new ComebackResponse(comeback.due(), comeback.lastRecordedOn());
	}

	/** 화면을 보였음 (같은 공백에는 다시 보이지 않는다) */
	@PostMapping("/comeback/check")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void check(@CurrentUserId Long userId) {
		comebacks.checked(userId);
	}

	record ComebackResponse(boolean due, LocalDate lastRecordedOn) {
	}

}
