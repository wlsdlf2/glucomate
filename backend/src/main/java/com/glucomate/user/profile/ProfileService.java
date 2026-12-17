package com.glucomate.user.profile;

import java.time.Clock;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.glucomate.common.error.CommonErrorCode;
import com.glucomate.common.error.GlucomateException;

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

	/**
	 * 규칙에 맞지 않는 항목이 하나라도 있으면 아무것도 바꾸지 않고 400.
	 */
	@Transactional
	public ProfileSettings update(long userId, ProfileChange change) {
		if (!policy.violations(change).isEmpty()) {
			throw new GlucomateException(CommonErrorCode.VALIDATION_FAILED);
		}
		var profile = find(userId);
		profile.apply(policy.apply(profile.settings(), change), clock.instant());
		return profile.settings();
	}

	private UserProfile find(long userId) {
		return profiles.findById(userId).orElseThrow(() -> new GlucomateException(CommonErrorCode.NOT_FOUND));
	}

}
