package com.glucomate.user;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.glucomate.common.error.CommonErrorCode;
import com.glucomate.common.error.GlucomateException;
import com.glucomate.user.domain.User;
import com.glucomate.user.domain.UserRepository;
import com.glucomate.user.consent.ConsentService;
import com.glucomate.user.profile.ProfileService;
import com.glucomate.user.withdrawal.WithdrawalService;

/**
 * user 모듈의 공개 서비스. 다른 모듈은 이 클래스로만 사용자를 다룬다.
 */
@Service
public class UserService {

	private final UserRepository users;

	private final ProfileService profileService;

	private final ConsentService consentService;

	private final Clock clock;

	private final org.springframework.context.ApplicationEventPublisher events;

	private final WithdrawalService withdrawalService;

	UserService(UserRepository users, ProfileService profileService, ConsentService consentService, Clock clock,
			org.springframework.context.ApplicationEventPublisher events, WithdrawalService withdrawalService) {
		this.withdrawalService = withdrawalService;
		this.users = users;
		this.profileService = profileService;
		this.consentService = consentService;
		this.clock = clock;
		this.events = events;
	}

	/** 온보딩을 마친다. 처음일 때만 {@link OnboardingCompleted}를 알린다 (시작 선물) */
	@Transactional
	public void completeOnboarding(long userId) {
		if (profileService.completeOnboarding(userId)) {
			events.publishEvent(new OnboardingCompleted(userId));
		}
	}

	/**
	 * 새 사용자를 기본 프로필과 함께 만들고 ID를 돌려준다.
	 */
	@Transactional
	public long createUser() {
		long userId = users.save(User.create(clock.instant())).getId();
		profileService.createDefault(userId);
		return userId;
	}

	/**
	 * 토큰의 사용자가 없으면(탈퇴 후 삭제 등) 404.
	 */
	@Transactional(readOnly = true)
	public UserView getUser(long userId) {
		return users.findById(userId)
				.map(user -> new UserView(user.getId(), user.getStatus().name()))
				.orElseThrow(() -> new GlucomateException(CommonErrorCode.NOT_FOUND));
	}

	/**
	 * 사용자의 타임존. 하루 경계(그날의 공복 값 · 타임라인)를 나눌 때 쓴다.
	 */
	@Transactional(readOnly = true)
	public ZoneId zoneOf(long userId) {
		return profileService.get(userId).timezone();
	}

	/**
	 * 공복 목표 범위 (mg/dL, 최소 · 최대 모두 있음).
	 */
	@Transactional(readOnly = true)
	public FastingTargetView fastingTargetOf(long userId) {
		var target = profileService.get(userId).fastingTarget();
		return new FastingTargetView(target.min(), target.max());
	}

	/**
	 * 식후 목표 범위 (mg/dL). 최소는 설정하지 않았으면 없음.
	 */
	@Transactional(readOnly = true)
	public PostMealTargetView postMealTargetOf(long userId) {
		var target = profileService.get(userId).postMealTarget();
		return new PostMealTargetView(target.min(), target.max());
	}

	/**
	 * 식사 후 식후 측정 알림까지의 시간(분).
	 */
	@Transactional(readOnly = true)
	public int postMealAlarmMinutesOf(long userId) {
		return profileService.get(userId).postMealAlarmMinutes();
	}

	/**
	 * 평소 측정 빈도. 측정 빈도 맞춤 · 짝 완성 별사탕 상한에 쓴다.
	 */
	@Transactional(readOnly = true)
	public MeasureFrequency measureFrequencyOf(long userId) {
		return MeasureFrequency.valueOf(profileService.measureFrequency(userId));
	}

	/**
	 * 민감정보(건강정보) 동의가 유효한지. 철회했으면 기록 API는 HEALTH_CONSENT_REVOKED로 막는다.
	 */
	@Transactional(readOnly = true)
	public boolean isHealthConsentActive(long userId) {
		return consentService.isHealthConsentActive(userId);
	}

	/**
	 * 건강정보를 새로 받는 요청(기록 · 복약 생성 · 수정)의 민감정보 동의 확인. 조회 · 삭제는 확인하지 않는다 (열람 · 삭제는 정보주체 권리).
	 */
	@Transactional(readOnly = true)
	public void requireHealthConsent(long userId) {
		if (!isHealthConsentActive(userId)) {
			throw new GlucomateException(UserErrorCode.HEALTH_CONSENT_REVOKED);
		}
	}

	/** 가입 시각 (기록이 없을 때 기록 공백 단계의 기준) */
	@Transactional(readOnly = true)
	public java.time.Instant joinedAt(long userId) {
		return users.findById(userId).orElseThrow().getCreatedAt();
	}

	/** 생활 시간 · 알림 대상 끼니 (알림 예정 시각의 기준) */
	@Transactional(readOnly = true)
	public RoutineView routineOf(long userId) {
		var r = profileService.routine(userId);
		return new RoutineView(r.wake(), r.fasting(), r.breakfast(), r.lunch(), r.dinner(), r.bed(),
				java.util.Set.copyOf(r.alarmMeals()), r.primaryMeasure(), r.usesMedication());
	}

	public record UserView(long id, String status) {
	}

	/**
	 * @param breakfast null = 안 먹음 (점심 · 저녁도 같음)
	 * @param primaryMeasure 하루 1회 미만일 때 주로 재는 쪽 (null = 고르지 않음)
	 * @param usesMedication 온보딩 답 (복약 알림은 활성 일정으로 판단, null = 아직 답하지 않음)
	 */
	public record RoutineView(java.time.LocalTime wake, java.time.LocalTime fasting, java.time.LocalTime breakfast,
			java.time.LocalTime lunch, java.time.LocalTime dinner, java.time.LocalTime bed,
			java.util.Set<String> alarmMeals, String primaryMeasure, Boolean usesMedication) {
	}

	public record FastingTargetView(int min, int max) {
	}

	public record PostMealTargetView(Integer min, int max) {
	}

	/** 탈퇴 · 데이터 파기. 이미 없는 사용자면 아무것도 하지 않는다 */
	public void withdraw(long userId) {
		withdrawalService.withdraw(userId);
	}

}
