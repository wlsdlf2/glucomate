package com.glucomate.auth.application;

import java.time.Clock;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.glucomate.auth.AuthErrorCode;
import com.glucomate.auth.account.AuthAccount;
import com.glucomate.auth.account.AuthAccountRepository;
import com.glucomate.auth.domain.RefreshTokenPolicy;
import com.glucomate.auth.domain.SocialProvider;
import com.glucomate.auth.social.SocialTokenVerifier;
import com.glucomate.auth.token.AccessTokenIssuer;
import com.glucomate.auth.token.RefreshToken;
import com.glucomate.auth.token.RefreshTokenRepository;
import com.glucomate.auth.token.RefreshTokenValues;
import com.glucomate.common.error.GlucomateException;
import com.glucomate.user.UserService;

@Service
public class AuthService {

	private final SocialTokenVerifier socialTokenVerifier;

	private final AuthAccountRepository accounts;

	private final RefreshTokenRepository refreshTokens;

	private final UserService userService;

	private final AccessTokenIssuer accessTokenIssuer;

	private final RefreshTokenPolicy refreshTokenPolicy;

	private final Clock clock;

	private final TransactionTemplate transaction;

	AuthService(SocialTokenVerifier socialTokenVerifier, AuthAccountRepository accounts,
			RefreshTokenRepository refreshTokens, UserService userService, AccessTokenIssuer accessTokenIssuer,
			RefreshTokenPolicy refreshTokenPolicy, Clock clock, PlatformTransactionManager transactionManager) {
		this.socialTokenVerifier = socialTokenVerifier;
		this.accounts = accounts;
		this.refreshTokens = refreshTokens;
		this.userService = userService;
		this.accessTokenIssuer = accessTokenIssuer;
		this.refreshTokenPolicy = refreshTokenPolicy;
		this.clock = clock;
		this.transaction = new TransactionTemplate(transactionManager);
	}

	/**
	 * 소셜 토큰을 검증하고, 처음 보는 소셜 계정이면 사용자를 만든다.
	 * 같은 계정의 첫 로그인이 동시에 들어와 다른 요청이 먼저 계정을 만들었으면(유니크 제약 위반)
	 * 새 트랜잭션으로 한 번 더 시도해 그 계정으로 로그인한다. 실패한 트랜잭션은 롤백 예정이라 다시 쓸 수 없다.
	 */
	public LoginResult login(SocialProvider provider, String socialToken) {
		var providerUserId = socialTokenVerifier.verify(provider, socialToken)
				.orElseThrow(() -> new GlucomateException(AuthErrorCode.SOCIAL_LOGIN_FAILED));
		try {
			return transaction.execute(status -> loginOnce(provider, providerUserId));
		}
		catch (DataIntegrityViolationException ex) {
			return transaction.execute(status -> loginOnce(provider, providerUserId));
		}
	}

	private LoginResult loginOnce(SocialProvider provider, String providerUserId) {
		var existing = accounts.findByProviderAndProviderUserId(provider, providerUserId);
		if (existing.isPresent()) {
			return new LoginResult(issueTokens(existing.get().getUserId()), false);
		}
		long userId = userService.createUser();
		accounts.save(new AuthAccount(userId, provider, providerUserId, clock.instant()));
		return new LoginResult(issueTokens(userId), true);
	}

	/**
	 * Refresh를 회전한다. 이미 쓴 토큰이 다시 오면 탈취로 보고 그 사용자의 Refresh를 모두 폐기한다.
	 * 폐기는 401 예외를 던진 뒤에도 남아야 하므로 GlucomateException으로 롤백하지 않는다.
	 */
	@Transactional(noRollbackFor = GlucomateException.class)
	public TokenPair refresh(String rawRefreshToken) {
		var token = refreshTokens.findByTokenHash(RefreshTokenValues.hash(rawRefreshToken))
				.orElseThrow(() -> new GlucomateException(AuthErrorCode.REFRESH_TOKEN_INVALID));
		var now = clock.instant();
		switch (refreshTokenPolicy.decide(token.state(), now)) {
			case ROTATE -> {
				if (refreshTokens.markUsed(token.getId(), now) == 1) {
					return issueTokens(token.getUserId());
				}
				// 같은 토큰으로 동시에 들어온 다른 요청이 먼저 회전했다 = 재사용
				throw reused(token.getUserId());
			}
			case REUSED -> throw reused(token.getUserId());
			default -> throw new GlucomateException(AuthErrorCode.REFRESH_TOKEN_INVALID);
		}
	}

	/**
	 * 그 사용자의 Refresh면 폐기한다. 다른 사용자의 토큰이거나 없는 토큰이면 아무것도 하지 않는다.
	 */
	@Transactional
	public void logout(long userId, String rawRefreshToken) {
		refreshTokens.revoke(RefreshTokenValues.hash(rawRefreshToken), userId, clock.instant());
	}

	private GlucomateException reused(Long userId) {
		refreshTokens.revokeAllOfUser(userId, clock.instant());
		return new GlucomateException(AuthErrorCode.REFRESH_TOKEN_REUSED);
	}

	private TokenPair issueTokens(long userId) {
		var access = accessTokenIssuer.issue(userId);
		var raw = RefreshTokenValues.newRaw();
		var issuedAt = clock.instant();
		var expiresAt = refreshTokenPolicy.expiresAt(issuedAt);
		refreshTokens.save(new RefreshToken(userId, RefreshTokenValues.hash(raw), issuedAt, expiresAt));
		return new TokenPair(access.value(), access.expiresAt(), raw, expiresAt);
	}

}
