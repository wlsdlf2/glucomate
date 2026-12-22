package com.glucomate.record.web;

import java.time.OffsetDateTime;
import java.util.UUID;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.glucomate.common.ratelimit.RateLimitRule;
import com.glucomate.common.ratelimit.RateLimited;
import com.glucomate.common.security.CurrentUserId;
import com.glucomate.record.application.RecordQuery;
import com.glucomate.record.domain.query.RecordPage;
import com.glucomate.record.application.MealCommand;
import com.glucomate.record.application.MealRecordService;
import com.glucomate.record.application.MealRecordView;
import com.glucomate.record.application.MealUpdate;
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
	@RateLimited(RateLimitRule.RECORD_WRITE)
	ResponseEntity<MealRecordView> create(@CurrentUserId Long userId, @Valid @RequestBody MealRequest request) {
		var command = new MealCommand(request.clientRequestId(), request.mealType(), request.eatenAt().toInstant(),
				request.menuText(), request.carbsG(), request.carbsLevel(), request.source(),
				request.recordedAt() != null ? request.recordedAt().toInstant() : null, request.missionId());
		var result = mealRecordService.create(userId, command);
		// 같은 clientRequestId의 기존 기록이면 200 (API 명세 '멱등 키')
		return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK).body(result.view());
	}

	@GetMapping("/meal-records")
	RecordPage<MealRecordView> list(@CurrentUserId Long userId,
			@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime from,
			@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime to,
			@RequestParam(required = false) Integer size, @RequestParam(required = false) String cursor) {
		return mealRecordService.list(userId, new RecordQuery(from.toInstant(), to.toInstant(), size, cursor));
	}

	@PatchMapping("/meal-records/{id}")
	MealRecordView update(@CurrentUserId Long userId, @PathVariable long id, @Valid @RequestBody MealUpdateRequest request) {
		return mealRecordService.update(userId, id, new MealUpdate(request.version(), request.mealType(), request.eatenAt().toInstant(),
				request.menuText(), request.carbsG(), request.carbsLevel()));
	}

	@DeleteMapping("/meal-records/{id}")
	ResponseEntity<Void> delete(@CurrentUserId Long userId, @PathVariable long id) {
		mealRecordService.delete(userId, id);
		return ResponseEntity.noContent().build();
	}

	/**
	 * 범위 검사(메뉴 길이 · 탄수화물 등)는 설정 키를 쓰는 MealRecordPolicy가 한다. 여기서는 필수 항목만.
	 * missionId는 식사를 넣은 실험 (확인은 mission이 함). notificationId(알림 이슈 묶음)는 받지 않는다 (모르는 항목은 무시).
	 */
	record MealRequest(@NotNull UUID clientRequestId, @NotNull MealType mealType, @NotNull OffsetDateTime eatenAt,
			String menuText, Integer carbsG, CarbsLevel carbsLevel, MealSource source, OffsetDateTime recordedAt,
			Long missionId) {
	}

	/**
	 * 수정 가능한 항목 전체 + 앱이 읽어 온 version. 메뉴 · 탄수화물을 보내지 않으면 비운다. source는 바꿀 수 없어
	 * 받지 않는다 (모르는 항목은 무시).
	 */
	record MealUpdateRequest(@NotNull Long version, @NotNull MealType mealType, @NotNull OffsetDateTime eatenAt,
			String menuText, Integer carbsG, CarbsLevel carbsLevel) {
	}

}
