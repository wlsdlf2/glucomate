package com.glucomate.user;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.glucomate.common.error.CommonErrorCode;
import com.glucomate.common.error.GlucomateException;
import com.glucomate.user.domain.User;
import com.glucomate.user.domain.UserRepository;

/**
 * user 모듈의 공개 서비스. 다른 모듈은 이 클래스로만 사용자를 다룬다.
 */
@Service
public class UserService {

	private final UserRepository users;

	private final Clock clock;

	UserService(UserRepository users, Clock clock) {
		this.users = users;
		this.clock = clock;
	}

	/**
	 * 새 사용자를 만들고 ID를 돌려준다.
	 */
	@Transactional
	public long createUser() {
		return users.save(User.create(clock.instant())).getId();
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
		return null;
	}

	/**
	 * 식사 후 식후 측정 알림까지의 시간(분).
	 */
	@Transactional(readOnly = true)
	public int postMealAlarmMinutesOf(long userId) {
		return 0;
	}

	public record UserView(long id, String status) {
	}

}
