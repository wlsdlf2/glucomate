package com.glucomate.auth.apple;

import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.interfaces.ECPrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Clock;
import java.time.Duration;
import java.util.Base64;
import java.util.Date;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.ECDSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;

/** Apple REST API의 client_secret: 개발자 키(.p8)로 서명한 ES256 JWT. 요청마다 짧게 만든다 */
public class AppleClientSecret {

	private static final Duration LIFETIME = Duration.ofMinutes(5);

	private final String teamId;

	private final String keyId;

	private final String clientId;

	private final ECPrivateKey key;

	private final Clock clock;

	/** privateKey는 .p8 내용. 머리말과 줄바꿈(환경 변수의 \n 글자 포함)은 있어도 된다 */
	public AppleClientSecret(String teamId, String keyId, String clientId, String privateKey, Clock clock) {
		this.teamId = teamId;
		this.keyId = keyId;
		this.clientId = clientId;
		this.key = parse(privateKey);
		this.clock = clock;
	}

	public String create() {
		var now = clock.instant();
		var claims = new JWTClaimsSet.Builder().issuer(teamId)
			.subject(clientId)
			.audience("https://appleid.apple.com")
			.issueTime(Date.from(now))
			.expirationTime(Date.from(now.plus(LIFETIME)))
			.build();
		var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.ES256).keyID(keyId).build(), claims);
		try {
			jwt.sign(new ECDSASigner(key));
		}
		catch (JOSEException e) {
			throw new IllegalStateException("Apple client secret을 서명하지 못했습니다");
		}
		return jwt.serialize();
	}

	private static ECPrivateKey parse(String pem) {
		var body = pem.replace("\\n", "").replaceAll("-----[A-Z ]+-----", "").replaceAll("\\s", "");
		try {
			var spec = new PKCS8EncodedKeySpec(Base64.getDecoder().decode(body));
			return (ECPrivateKey) KeyFactory.getInstance("EC").generatePrivate(spec);
		}
		catch (GeneralSecurityException | IllegalArgumentException | ClassCastException e) {
			// 원인 예외에 키 일부가 담길 수 있어 붙이지 않는다
			throw new IllegalStateException("설정값을 읽을 수 없습니다: glucomate.auth.apple.private-key");
		}
	}

}
