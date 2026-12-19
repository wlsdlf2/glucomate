package com.glucomate.notification.push;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.function.Supplier;

import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 서비스 계정 키(JSON)로 FCM용 OAuth 액세스 토큰을 받는다 (JWT bearer grant). 받은 토큰은 만료 5분 전까지 다시 쓴다. 키 파일 경로는
 * `GOOGLE_APPLICATION_CREDENTIALS`, 커밋하지 않는다.
 */
public class ServiceAccountToken implements Supplier<String> {

	static final String SCOPE = "https://www.googleapis.com/auth/firebase.messaging";

	private static final Duration LIFETIME = Duration.ofHours(1);

	private static final Duration REFRESH_BEFORE = Duration.ofMinutes(5);

	private static final JsonMapper JSON = JsonMapper.builder().build();

	/** 키 파일에서 쓰는 값 */
	public record Account(String clientEmail, String privateKeyPem, String tokenUri) {

		public static Account read(Path file) throws java.io.IOException {
			JsonNode node = JSON.readTree(Files.readString(file));
			return new Account(node.get("client_email").asString(), node.get("private_key").asString(),
					node.get("token_uri").asString());
		}

	}

	private final Account account;

	private final RestClient client;

	private final Clock clock;

	private String token;

	private Instant expiresAt = Instant.MIN;

	public ServiceAccountToken(Account account, RestClient client, Clock clock) {
		this.account = account;
		this.client = client;
		this.clock = clock;
	}

	@Override
	public synchronized String get() {
		var now = clock.instant();
		if (token == null || now.isAfter(expiresAt.minus(REFRESH_BEFORE))) {
			var form = new LinkedMultiValueMap<String, String>();
			form.add("grant_type", "urn:ietf:params:oauth:grant-type:jwt-bearer");
			form.add("assertion", assertion(account, now));
			JsonNode response = client.post()
				.uri(account.tokenUri())
				.contentType(MediaType.APPLICATION_FORM_URLENCODED)
				.body(form)
				.retrieve()
				.body(JsonNode.class);
			if (response == null || response.get("access_token") == null) {
				throw new IllegalStateException("no access token");
			}
			token = response.get("access_token").asString();
			expiresAt = now.plusSeconds(response.path("expires_in").asLong(LIFETIME.toSeconds()));
		}
		return token;
	}

	/** RS256으로 서명한 JWT (Google OAuth 서비스 계정 흐름) */
	static String assertion(Account account, Instant now) {
		try {
			var header = encode(JSON.writeValueAsBytes(Map.of("alg", "RS256", "typ", "JWT")));
			var claims = encode(JSON.writeValueAsBytes(Map.of("iss", account.clientEmail(), "scope", SCOPE, "aud",
					account.tokenUri(), "iat", now.getEpochSecond(), "exp", now.plus(LIFETIME).getEpochSecond())));
			var signer = Signature.getInstance("SHA256withRSA");
			signer.initSign(privateKey(account.privateKeyPem()));
			signer.update((header + "." + claims).getBytes(StandardCharsets.US_ASCII));
			return header + "." + claims + "." + encode(signer.sign());
		}
		catch (java.security.GeneralSecurityException e) {
			throw new IllegalStateException("cannot sign service account assertion", e);
		}
	}

	private static PrivateKey privateKey(String pem) throws java.security.GeneralSecurityException {
		var base64 = pem.replace("-----BEGIN PRIVATE KEY-----", "")
			.replace("-----END PRIVATE KEY-----", "")
			.replaceAll("\\s", "");
		return KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(base64)));
	}

	private static String encode(byte[] bytes) {
		return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
	}

}
