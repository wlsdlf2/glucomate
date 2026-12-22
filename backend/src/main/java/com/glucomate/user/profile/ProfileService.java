package com.glucomate.user.profile;

import java.time.Clock;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.glucomate.common.error.CommonErrorCode;
import com.glucomate.common.error.GlucomateException;
import com.glucomate.common.error.GlucomateException.FieldViolation;

@Service
public class ProfileService {

	private final UserProfileRepository profiles;

	private final ProfilePolicy policy;

	private final ProfileSettings defaults;

	private final Clock clock;

	ProfileService(UserProfileRepository profiles, ProfilePolicy policy, ProfileSettings defaults, Clock clock) {
		this.profiles = profiles;
		this.policy = policy;
		this.defaults = defaults;
		this.clock = clock;
	}

	@Transactional
	public void createDefault(long userId) {
		profiles.save(UserProfile.create(userId, defaults, clock.instant()));
	}

	@Transactional(readOnly = true)
	public ProfileSettings get(long userId) {
		return find(userId).settings();
	}

	@Transactional(readOnly = true)
	public String measureFrequency(long userId) {
		return find(userId).measureFrequency();
	}

	/**
	 * 규칙에 맞지 않는 항목이 하나라도 있으면 아무것도 바꾸지 않고 400.
	 */
	@Transactional
	public ProfileSettings update(long userId, ProfileChange change) {
		return update(userId, change, RoutineChange.NONE);
	}

	/** 프로필 · 생활 시간을 함께. 틀린 항목이 하나라도 있으면 아무것도 바꾸지 않는다 */
	@Transactional
	public ProfileSettings update(long userId, ProfileChange change, RoutineChange routine) {
		var violations = new java.util.ArrayList<>(policy.violations(change));
		violations.addAll(routine.violations());
		if (!violations.isEmpty()) {
			throw new GlucomateException(CommonErrorCode.VALIDATION_FAILED, violations.stream()
					.map(field -> new FieldViolation(field, CommonErrorCode.VALIDATION_FAILED))
					.toList());
		}
		var profile = find(userId);
		profile.apply(policy.apply(profile.settings(), change), clock.instant());
		profile.applyRoutine(routine.applyTo(profile.routine()), clock.instant());
		return profile.settings();
	}

	@Transactional(readOnly = true)
	public boolean onboardingCompleted(long userId) {
		return find(userId).onboardingCompleted();
	}

	/** @return 처음 마쳤으면 true */
	@Transactional
	public boolean completeOnboarding(long userId) {
		return find(userId).completeOnboarding(clock.instant());
	}

	@Transactional(readOnly = true)
	public RoutineSettings routine(long userId) {
		return find(userId).routine();
	}

	private UserProfile find(long userId) {
		return profiles.findById(userId).orElseThrow(() -> new GlucomateException(CommonErrorCode.NOT_FOUND));
	}

}
