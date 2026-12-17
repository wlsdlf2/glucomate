package com.glucomate.user;

import java.time.Clock;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

}
