package com.glucomate.record.web;

import java.time.OffsetDateTime;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.glucomate.common.security.CurrentUserId;
import com.glucomate.record.application.MealCommand;
import com.glucomate.record.application.MealRecordService;
import com.glucomate.record.application.MealRecordView;
import com.glucomate.record.domain.meal.CarbsLevel;
import com.glucomate.record.domain.meal.MealSource;
import com.glucomate.record.domain.meal.MealType;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

@RestController
class MealRecordController {

	private final MealRecordService mealRecordService;

	MealRecordController(MealRecordService mealRecordService) {
		this.mealRecordService = mealRecordService;
	}

	@PostMapping("/meal-records")
	ResponseEntity<MealRecordView> create(@CurrentUserId Long userId, @Valid @RequestBody MealRequest request) {
		var command = new MealCommand(request.clientRequestId(), request.mealType(), request.eatenAt().toInstant(),
				request.menuText(), request.carbsG(), request.carbsLevel(), request.source(),
				request.recordedAt() != null ? request.recordedAt().toInstant() : null);
		var result = mealRecordService.create(userId, command);
		// 같은 clientRequestId의 기존 기록이면 200 (API 명세 '멱등 키')
		return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK).body(result.view());
	}

	/**
	 * 범위 검사(메뉴 길이 · 탄수화물 등)는 설정 키를 쓰는 MealRecordPolicy가 한다. 여기서는 필수 항목만.
	 * missionId(Phase 3) · notificationId(알림 이슈 묶음)는 받지 않는다 (모르는 항목은 무시).
	 */
	record MealRequest(@NotNull UUID clientRequestId, @NotNull MealType mealType, @NotNull OffsetDateTime eatenAt,
			String menuText, Integer carbsG, CarbsLevel carbsLevel, MealSource source, OffsetDateTime recordedAt) {
	}

}
