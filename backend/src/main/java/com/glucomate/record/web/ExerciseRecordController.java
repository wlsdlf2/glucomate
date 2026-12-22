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
import com.glucomate.record.application.ExerciseCommand;
import com.glucomate.record.application.ExerciseRecordService;
import com.glucomate.record.application.ExerciseRecordView;
import com.glucomate.record.application.ExerciseUpdate;
import com.glucomate.record.domain.exercise.ExerciseIntensity;
import com.glucomate.record.domain.exercise.ExerciseKind;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

@RestController
class ExerciseRecordController {

	private final ExerciseRecordService exerciseRecordService;

	ExerciseRecordController(ExerciseRecordService exerciseRecordService) {
		this.exerciseRecordService = exerciseRecordService;
	}

	@PostMapping("/exercise-records")
	@RateLimited(RateLimitRule.RECORD_WRITE)
	ResponseEntity<ExerciseRecordView> create(@CurrentUserId Long userId,
			@Valid @RequestBody ExerciseRequest request) {
		var command = new ExerciseCommand(request.clientRequestId(), request.kind(), request.startedAt().toInstant(),
				request.durationMin(), request.intensity(),
				request.recordedAt() != null ? request.recordedAt().toInstant() : null);
		var result = exerciseRecordService.create(userId, command);
		// 같은 clientRequestId의 기존 기록이면 200 (API 명세 '멱등 키')
		return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK).body(result.view());
	}

	@GetMapping("/exercise-records")
	RecordPage<ExerciseRecordView> list(@CurrentUserId Long userId,
			@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime from,
			@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime to,
			@RequestParam(required = false) Integer size, @RequestParam(required = false) String cursor) {
		return exerciseRecordService.list(userId, new RecordQuery(from.toInstant(), to.toInstant(), size, cursor));
	}

	@PatchMapping("/exercise-records/{id}")
	ExerciseRecordView update(@CurrentUserId Long userId, @PathVariable long id, @Valid @RequestBody ExerciseUpdateRequest request) {
		return exerciseRecordService.update(userId, id, new ExerciseUpdate(request.version(), request.kind(), request.startedAt().toInstant(),
				request.durationMin(), request.intensity()));
	}

	@DeleteMapping("/exercise-records/{id}")
	ResponseEntity<Void> delete(@CurrentUserId Long userId, @PathVariable long id) {
		exerciseRecordService.delete(userId, id);
		return ResponseEntity.noContent().build();
	}

	/** 범위 검사(운동 시간 등)는 설정 키를 쓰는 ExerciseRecordPolicy가 한다. 여기서는 필수 항목만 */
	record ExerciseRequest(@NotNull UUID clientRequestId, @NotNull ExerciseKind kind,
			@NotNull OffsetDateTime startedAt, @NotNull Integer durationMin, @NotNull ExerciseIntensity intensity,
			OffsetDateTime recordedAt) {
	}

	/** 수정 가능한 항목 전체 + 앱이 읽어 온 version. 범위 검사는 ExerciseRecordPolicy가 */
	record ExerciseUpdateRequest(@NotNull Long version, @NotNull ExerciseKind kind, @NotNull OffsetDateTime startedAt,
			@NotNull Integer durationMin, @NotNull ExerciseIntensity intensity) {
	}

}
