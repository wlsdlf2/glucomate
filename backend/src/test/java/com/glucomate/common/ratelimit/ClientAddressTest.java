package com.glucomate.common.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@DisplayName("IP별 제한의 기준 주소")
class ClientAddressTest {

	@ParameterizedTest(name = "{0} · {1} 같은 곳으로 보는지: {2}")
	@CsvSource({ "203.0.113.1, 203.0.113.1, true", "203.0.113.1, 203.0.113.2, false",
			"2001:db8:1:2::1, 2001:db8:1:2:ffff::9, true", "2001:db8:1:2::1, 2001:db8:1:3::1, false" })
	@DisplayName("IPv4는 주소 전체, IPv6는 한 가입자가 받는 앞 64비트로 센다")
	void group(String a, String b, boolean same) {
		assertThat(ClientAddress.group(a).equals(ClientAddress.group(b))).isEqualTo(same);
	}

}
