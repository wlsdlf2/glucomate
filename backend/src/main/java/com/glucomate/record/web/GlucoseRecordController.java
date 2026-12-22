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
import com.glucomate.record.application.GlucoseCommand;
import com.glucomate.record.application.GlucoseRecordService;
import com.glucomate.record.application.GlucoseRecordView;
import com.glucomate.record.application.GlucoseUpdate;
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
	@RateLimited(RateLimitRule.RECORD_WRITE)
	ResponseEntity<GlucoseRecordView> create(@CurrentUserId Long userId, @Valid @RequestBody GlucoseRequest request) {
		var command = new GlucoseCommand(request.clientRequestId(), request.valueMgDl(),
				request.measuredAt().toInstant(), request.context(), request.memo(),
				request.recordedAt() != null ? request.recordedAt().toInstant() : null);
		var result = glucoseRecordService.create(userId, command);
		// 같은 clientRequestId의 기존 기록이면 200 (API 명세 '멱등 키')
		return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK).body(result.view());
	}

	@GetMapping("/glucose-records")
	RecordPage<GlucoseRecordView> list(@CurrentUserId Long userId,
			@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime from,
			@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime to,
			@RequestParam(required = false) Integer size, @RequestParam(required = false) String cursor) {
		return glucoseRecordService.list(userId, new RecordQuery(from.toInstant(), to.toInstant(), size, cursor));
	}

	@PatchMapping("/glucose-records/{id}")
	GlucoseRecordView update(@CurrentUserId Long userId, @PathVariable long id, @Valid @RequestBody GlucoseUpdateRequest request) {
		return glucoseRecordService.update(userId, id, new GlucoseUpdate(request.version(), request.valueMgDl(), request.measuredAt().toInstant(),
				request.context(), request.memo()));
	}

	@DeleteMapping("/glucose-records/{id}")
	ResponseEntity<Void> delete(@CurrentUserId Long userId, @PathVariable long id) {
		glucoseRecordService.delete(userId, id);
		return ResponseEntity.noContent().build();
	}

	/** 범위 검사(20~600 등)는 설정 키를 쓰는 GlucoseRecordPolicy가 한다. 여기서는 필수 항목만 */
	record GlucoseRequest(@NotNull UUID clientRequestId, @NotNull Integer valueMgDl,
			@NotNull OffsetDateTime measuredAt, @NotNull GlucoseContext context, String memo,
			OffsetDateTime recordedAt) {
	}

	/**
	 * 수정 가능한 항목 전체 + 앱이 읽어 온 version. memo를 보내지 않으면 비운다. 범위 검사는 GlucoseRecordPolicy가.
	 */
	record GlucoseUpdateRequest(@NotNull Long version, @NotNull Integer valueMgDl, @NotNull OffsetDateTime measuredAt,
			@NotNull GlucoseContext context, String memo) {
	}

}
