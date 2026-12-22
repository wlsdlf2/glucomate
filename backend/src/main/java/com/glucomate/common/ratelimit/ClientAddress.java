package com.glucomate.common.ratelimit;

import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.HexFormat;

/** 요청을 보낸 곳을 묶는 기준 */
final class ClientAddress {

	private ClientAddress() {
	}

	/**
	 * IPv6는 가입자 한 명이 앞 64비트(그 안의 주소는 마음대로 바꿀 수 있음)를 통째로 받으므로 그만큼만 본다.
	 * @param remoteAddress 서블릿이 준 숫자 주소 (이름이 아니라 DNS를 찾지 않음)
	 */
	static String group(String remoteAddress) {
		if (!remoteAddress.contains(":")) {
			return remoteAddress;
		}
		try {
			var address = InetAddress.getByName(remoteAddress);
			return address instanceof Inet6Address ? HexFormat.of().formatHex(address.getAddress(), 0, 8)
					: address.getHostAddress();
		}
		catch (UnknownHostException e) {
			return remoteAddress;
		}
	}

}
