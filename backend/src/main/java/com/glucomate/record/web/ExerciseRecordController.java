package com.glucomate.record.web;

import java.time.OffsetDateTime;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.glucomate.common.security.CurrentUserId;
import com.glucomate.record.application.ExerciseCommand;
import com.glucomate.record.application.ExerciseRecordService;
import com.glucomate.record.application.ExerciseRecordView;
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
	ResponseEntity<ExerciseRecordView> create(@CurrentUserId Long userId,
			@Valid @RequestBody ExerciseRequest request) {
		var command = new ExerciseCommand(request.clientRequestId(), request.kind(), request.startedAt().toInstant(),
				request.durationMin(), request.intensity(),
				request.recordedAt() != null ? request.recordedAt().toInstant() : null);
		var result = exerciseRecordService.create(userId, command);
		// 같은 clientRequestId의 기존 기록이면 200 (API 명세 '멱등 키')
		return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK).body(result.view());
	}

	/** 범위 검사(운동 시간 등)는 설정 키를 쓰는 ExerciseRecordPolicy가 한다. 여기서는 필수 항목만 */
	record ExerciseRequest(@NotNull UUID clientRequestId, @NotNull ExerciseKind kind,
			@NotNull OffsetDateTime startedAt, @NotNull Integer durationMin, @NotNull ExerciseIntensity intensity,
			OffsetDateTime recordedAt) {
	}

}
