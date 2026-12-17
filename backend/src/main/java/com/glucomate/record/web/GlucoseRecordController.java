package com.glucomate.record.web;

import java.time.OffsetDateTime;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.glucomate.common.security.CurrentUserId;
import com.glucomate.record.application.GlucoseCommand;
import com.glucomate.record.application.GlucoseRecordService;
import com.glucomate.record.application.GlucoseRecordView;
import com.glucomate.record.domain.glucose.GlucoseContext;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

@RestController
class GlucoseRecordController {

	private final GlucoseRecordService glucoseRecordService;

	GlucoseRecordController(GlucoseRecordService glucoseRecordService) {
		this.glucoseRecordService = glucoseRecordService;
	}

	@PostMapping("/glucose-records")
	ResponseEntity<GlucoseRecordView> create(@CurrentUserId Long userId, @Valid @RequestBody GlucoseRequest request) {
		var command = new GlucoseCommand(request.clientRequestId(), request.valueMgDl(),
				request.measuredAt().toInstant(), request.context(), request.memo(),
				request.recordedAt() != null ? request.recordedAt().toInstant() : null);
		var result = glucoseRecordService.create(userId, command);
		// 같은 clientRequestId의 기존 기록이면 200 (API 명세 '멱등 키')
		return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK).body(result.view());
	}

	/** 범위 검사(20~600 등)는 설정 키를 쓰는 GlucoseRecordPolicy가 한다. 여기서는 필수 항목만 */
	record GlucoseRequest(@NotNull UUID clientRequestId, @NotNull Integer valueMgDl,
			@NotNull OffsetDateTime measuredAt, @NotNull GlucoseContext context, String memo,
			OffsetDateTime recordedAt) {
	}

}
