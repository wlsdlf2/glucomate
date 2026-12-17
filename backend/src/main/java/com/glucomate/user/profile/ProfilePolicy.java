package com.glucomate.user.profile;

import java.util.List;

/**
 * 프로필 수정 규칙. Spring · DB에 의존하지 않는다.
 */
public class ProfilePolicy {

	private final ProfileLimits limits;

	public ProfilePolicy(ProfileLimits limits) {
		this.limits = limits;
	}

	/**
	 * 규칙에 맞지 않는 항목 이름. 비어 있으면 저장할 수 있다. 보내지 않은 항목은 검사하지 않는다.
	 */
	public List<String> violations(ProfileChange change) {
		return List.of();
	}

	/**
	 * 보낸 항목만 바꾼 새 값. violations가 비어 있을 때만 부른다.
	 */
	public ProfileSettings apply(ProfileSettings current, ProfileChange change) {
		return current;
	}

}
