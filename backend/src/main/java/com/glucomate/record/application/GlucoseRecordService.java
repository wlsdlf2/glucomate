package com.glucomate.record.application;

import java.time.Clock;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.glucomate.common.error.CommonErrorCode;
import com.glucomate.common.error.GlucomateException;
import com.glucomate.common.error.GlucomateException.FieldViolation;
import com.glucomate.record.GlucoseRecorded;
import com.glucomate.record.RecordErrorCode;
import com.glucomate.record.domain.glucose.GlucoseInput;
import com.glucomate.record.domain.glucose.GlucoseRecordPolicy;
import com.glucomate.record.domain.glucose.SafetyNoticePolicy;
import com.glucomate.record.glucose.GlucoseRecord;
import com.glucomate.record.glucose.GlucoseRecordRepository;
import com.glucomate.user.UserService;

@Service
public class GlucoseRecordService {

	private final GlucoseRecordRepository records;

	private final GlucoseRecordPolicy policy;

	private final SafetyNoticePolicy safetyNoticePolicy;

	private final UserService userService;

	private final ApplicationEventPublisher events;

	private final Clock clock;

	GlucoseRecordService(GlucoseRecordRepository records, GlucoseRecordPolicy policy,
			SafetyNoticePolicy safetyNoticePolicy, UserService userService, ApplicationEventPublisher events,
			Clock clock) {
		this.records = records;
		this.policy = policy;
		this.safetyNoticePolicy = safetyNoticePolicy;
		this.userService = userService;
		this.events = events;
		this.clock = clock;
	}

	/**
	 * 민감정보 동의가 유효하고 입력 규칙에 맞으면 저장하고 GlucoseRecorded를 발행한다.
	 */
	@Transactional
	public GlucoseRecordView create(long userId, GlucoseCommand command) {
		if (!userService.isHealthConsentActive(userId)) {
			throw new GlucomateException(RecordErrorCode.HEALTH_CONSENT_REVOKED);
		}
		var now = clock.instant();
		var input = new GlucoseInput(command.valueMgDl(), command.measuredAt(), command.context(), command.memo(),
				command.recordedAt());
		var violations = policy.violations(input, now);
		if (!violations.isEmpty()) {
			throw new GlucomateException(CommonErrorCode.VALIDATION_FAILED, violations.stream()
					.map(v -> new FieldViolation(v.field(), RecordErrorCode.valueOf(v.code())))
					.toList());
		}
		var recordedAt = command.recordedAt() != null ? command.recordedAt() : now;
		var record = records.save(GlucoseRecord.create(userId, command.clientRequestId(), input, recordedAt, now));
		events.publishEvent(new GlucoseRecorded(record.getId(), userId, record.getMeasuredAt(),
				record.getContext().name()));
		return viewOf(record);
	}

	private GlucoseRecordView viewOf(GlucoseRecord record) {
		return new GlucoseRecordView(record.getId(), record.getValueMgDl(), record.getMeasuredAt(),
				record.getContext(), record.getMemo(), null,
				safetyNoticePolicy.noticeFor(record.getValueMgDl()).orElse(null));
	}

}
