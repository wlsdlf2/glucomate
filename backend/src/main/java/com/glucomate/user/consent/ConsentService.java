package com.glucomate.user.consent;

import java.time.Clock;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.glucomate.common.error.CommonErrorCode;
import com.glucomate.common.error.GlucomateException;
import com.glucomate.user.RequiredConsentsCompleted;

/**
 * 필수 동의 완료 = 필수 항목마다 한 번이라도 동의한 행이 있음.
 * 민감정보 철회 뒤의 기록 제한은 기록 API(HEALTH_CONSENT_REVOKED)가 맡는다.
 */
@Service
public class ConsentService {

	private static final Set<ConsentType> REQUIRED = Arrays.stream(ConsentType.values())
			.filter(ConsentType::required)
			.collect(Collectors.toUnmodifiableSet());

	private final ConsentRepository consents;

	private final Clock clock;

	private final ApplicationEventPublisher events;

	ConsentService(ConsentRepository consents, Clock clock, ApplicationEventPublisher events) {
		this.consents = consents;
		this.clock = clock;
		this.events = events;
	}

	@Transactional(readOnly = true)
	public boolean isRequiredCompleted(long userId) {
		return consents.findAgreedTypes(userId).containsAll(REQUIRED);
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
		var latest = new EnumMap<ConsentType, Consent>(ConsentType.class);
		consents.findByUserIdOrderByIdAsc(userId).forEach(consent -> latest.put(consent.getType(), consent));
		return new ConsentStatus(isRequiredCompleted(userId), List.copyOf(latest.values()));
	}

	/**
	 * 필수 동의를 마치기 전에는 필수 항목을 한 번에 모두 동의해야 한다. 철회는 철회할 수 있는 항목만.
	 * 규칙에 맞지 않으면 아무것도 저장하지 않는다.
	 */
	@Transactional
	public ConsentStatus save(long userId, List<ConsentItem> items) {
		validate(userId, items);
		boolean completedBefore = isRequiredCompleted(userId);
		var now = clock.instant();
		items.forEach(item -> consents.save(Consent.of(userId, item.type(), item.version(), item.agreed(), now)));
		var status = status(userId);
		if (!completedBefore && status.requiredCompleted()) {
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
		if (!isRequiredCompleted(userId)) {
			var agreedNow = items.stream().filter(ConsentItem::agreed).map(ConsentItem::type)
					.collect(Collectors.toSet());
			if (!agreedNow.containsAll(REQUIRED)) {
				throw invalid();
			}
		}
	}

	private static GlucomateException invalid() {
		return new GlucomateException(CommonErrorCode.VALIDATION_FAILED);
	}

}
