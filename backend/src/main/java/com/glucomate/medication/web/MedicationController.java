package com.glucomate.medication.web;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.glucomate.common.ratelimit.RateLimitRule;
import com.glucomate.common.ratelimit.RateLimited;
import com.glucomate.common.security.CurrentUserId;
import com.glucomate.medication.application.MedicationService;
import com.glucomate.medication.application.MedicationService.LogView;
import com.glucomate.medication.application.MedicationService.ScheduleView;
import com.glucomate.medication.domain.MedicationSlot;
import com.glucomate.medication.domain.RepeatType;
import com.glucomate.medication.domain.ScheduleSpec;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** 복약 API (API 명세 '복약', docs/phase4-issues.md 38번) */
@RestController
class MedicationController {

	private final MedicationService medications;

	MedicationController(MedicationService medications) {
		this.medications = medications;
	}

	@GetMapping("/medication-schedules")
	ScheduleList list(@CurrentUserId Long userId) {
		return new ScheduleList(medications.list(userId).stream().map(ScheduleResponse::of).toList());
	}

	/** 같은 시점 · 같은 내용이면 200 기존 일정 */
	@PostMapping("/medication-schedules")
	ResponseEntity<ScheduleResponse> create(@CurrentUserId Long userId, @Valid @RequestBody ScheduleRequest request) {
		var created = medications.create(userId, request.spec());
		return ResponseEntity.status(created.created() ? HttpStatus.CREATED : HttpStatus.OK)
			.body(ScheduleResponse.of(created.schedule()));
	}

	@PatchMapping("/medication-schedules/{id}")
	ScheduleResponse update(@CurrentUserId Long userId, @PathVariable long id,
			@Valid @RequestBody ScheduleRequest request) {
		return ScheduleResponse.of(medications.update(userId, id, request.spec()));
	}

	/** 비활성화 (체크 기록은 남김) */
	@DeleteMapping("/medication-schedules/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@CurrentUserId Long userId, @PathVariable long id) {
		medications.delete(userId, id);
	}

	@GetMapping("/medication-logs")
	DayResponse day(@CurrentUserId Long userId,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
		var day = date == null ? medications.today(userId) : date;
		return new DayResponse(day, medications.day(userId, day).stream().map(LogResponse::of).toList());
	}

	@PutMapping("/medication-logs")
	@RateLimited(RateLimitRule.RECORD_WRITE)
	LogResponse check(@CurrentUserId Long userId, @Valid @RequestBody CheckRequest request) {
		return LogResponse.of(medications.check(userId, request.scheduleId(), request.date(), request.status(),
				request.source()));
	}

	record ScheduleRequest(@NotNull MedicationSlot slot, LocalTime customTime, List<@NotNull String> labels,
			@NotNull RepeatType repeat, Set<@NotNull @Min(1) @Max(7) Integer> daysOfWeek) {

		ScheduleSpec spec() {
			return new ScheduleSpec(slot, customTime, labels, repeat, daysOfWeek == null ? Set.of()
					: daysOfWeek.stream().map(DayOfWeek::of).collect(Collectors.toSet()));
		}

		/** 별칭(약 이름)은 개수만 */
		@Override
		public String toString() {
			return "ScheduleRequest[slot=" + slot + ", repeat=" + repeat + ", labels="
					+ (labels == null ? 0 : labels.size()) + "]";
		}

	}

	record CheckRequest(@NotNull Long scheduleId, @NotNull LocalDate date,
			@NotNull @Pattern(regexp = "TAKEN|MISSED") String status,
			@NotNull @Pattern(regexp = "NOTIFICATION|HOME|MEAL_FLOW") String source) {
	}

	record ScheduleList(List<ScheduleResponse> items) {
	}

	/** daysOfWeek: 1 = 월 ~ 7 = 일 */
	record ScheduleResponse(long id, MedicationSlot slot, String slotLabel, LocalTime customTime, List<String> labels,
			RepeatType repeat, List<Integer> daysOfWeek) {

		static ScheduleResponse of(ScheduleView view) {
			var s = view.spec();
			return new ScheduleResponse(view.id(), s.slot(), s.slot().label(), s.customTime(), s.labels(), s.repeat(),
					s.daysOfWeek().stream().map(DayOfWeek::getValue).sorted().toList());
		}

		/** 별칭(약 이름)은 개수만 */
		@Override
		public String toString() {
			return "ScheduleResponse[id=" + id + ", slot=" + slot + ", labels=" + labels.size() + "]";
		}

	}

	record DayResponse(LocalDate date, List<LogResponse> items) {
	}

	/** status · checkedAt은 체크하지 않았으면 null */
	record LogResponse(long scheduleId, MedicationSlot slot, String slotLabel, LocalTime customTime,
			List<String> labels, String status, Instant checkedAt) {

		static LogResponse of(LogView view) {
			var s = view.spec();
			return new LogResponse(view.scheduleId(), s.slot(), s.slot().label(), s.customTime(), s.labels(),
					view.status(), view.checkedAt());
		}

		/** 별칭(약 이름)은 개수만 */
		@Override
		public String toString() {
			return "LogResponse[scheduleId=" + scheduleId + ", slot=" + slot + ", status=" + status + "]";
		}

	}

}
