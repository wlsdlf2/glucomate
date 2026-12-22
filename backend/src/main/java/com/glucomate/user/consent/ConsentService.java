package com.glucomate.user.consent;

import java.time.Clock;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.glucomate.common.error.CommonErrorCode;
import com.glucomate.common.error.GlucomateException;
import com.glucomate.user.RequiredConsentsCompleted;

/**
 * 필수 동의 완료 = 필수 항목마다 지금 버전에 동의했거나, 동의한 뒤 철회함 ({@link ConsentRules}).
 * 민감정보 철회 뒤의 기록 제한은 기록 API(HEALTH_CONSENT_REVOKED)가 맡는다.
 */
@Service
public class ConsentService {

	private final ConsentRepository consents;

	private final ConsentRules rules;

	private final Clock clock;

	private final ApplicationEventPublisher events;

	ConsentService(ConsentRepository consents, ConsentRules rules, Clock clock, ApplicationEventPublisher events) {
		this.consents = consents;
		this.rules = rules;
		this.clock = clock;
		this.events = events;
	}

	@Transactional(readOnly = true)
	public boolean isRequiredCompleted(long userId) {
		return rules.pending(latest(userId)).isEmpty();
	}

	/**
	 * 민감정보(건강정보) 동의의 최신 상태가 동의이면 true. 철회했거나 동의한 적이 없으면 false.
	 */
	@Transactional(readOnly = true)
	public boolean isHealthConsentActive(long userId) {
		return consents.findFirstByUserIdAndTypeOrderByIdDesc(userId, ConsentType.SENSITIVE_HEALTH)
				.map(Consent::isAgreed)
				.orElse(false);
	}

	@Transactional(readOnly = true)
	public ConsentStatus status(long userId) {
		var latest = latest(userId);
		return new ConsentStatus(List.copyOf(rules.pending(latest)), List.copyOf(latest.values()));
	}

	/** 종류별 마지막 동의 · 철회 */
	private Map<ConsentType, Consent> latest(long userId) {
		var latest = new EnumMap<ConsentType, Consent>(ConsentType.class);
		consents.findByUserIdOrderByIdAsc(userId).forEach(consent -> latest.put(consent.getType(), consent));
		return latest;
	}

	/**
	 * 필수 동의를 마치기 전(약관이 바뀐 뒤 포함)에는 남은 필수 항목을 한 번에 모두, 지금 버전으로 동의해야 한다. 철회는 철회할 수 있는 항목만.
	 * 규칙에 맞지 않으면 아무것도 저장하지 않는다.
	 */
	@Transactional
	public ConsentStatus save(long userId, List<ConsentItem> items) {
		validate(userId, items);
		boolean firstTime = latest(userId).isEmpty();
		var now = clock.instant();
		items.forEach(item -> consents.save(Consent.of(userId, item.type(), item.version(), item.agreed(), now)));
		var status = status(userId);
		if (firstTime && status.requiredCompleted()) {
			events.publishEvent(new RequiredConsentsCompleted(userId));
		}
		return status;
	}

	private void validate(long userId, List<ConsentItem> items) {
		var types = items.stream().map(ConsentItem::type).collect(Collectors.toSet());
		if (types.size() != items.size()) {
			throw invalid();
		}
		if (items.stream().anyMatch(item -> !item.agreed() && !item.type().revocable())) {
			throw invalid();
		}
		if (items.stream().anyMatch(item -> item.agreed() && !rules.current(item.type(), item.version()))) {
			throw invalid();
		}
		var agreedNow = items.stream().filter(ConsentItem::agreed).map(ConsentItem::type).collect(Collectors.toSet());
		if (!agreedNow.containsAll(rules.pending(latest(userId)))) {
			throw invalid();
		}
	}

	private static GlucomateException invalid() {
		return new GlucomateException(CommonErrorCode.VALIDATION_FAILED);
	}

}
