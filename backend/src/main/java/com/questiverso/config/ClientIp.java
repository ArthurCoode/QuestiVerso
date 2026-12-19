package com.questiverso.config;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import jakarta.servlet.http.HttpServletRequest;

@Component
public class ClientIp {

	static final String SECRET_HEADER = "X-QV-Proxy-Secret";

	static final String IP_HEADER = "X-QV-Client-IP";

	private static final Pattern ADDRESS = Pattern.compile("[0-9A-Fa-f:.]{2,45}");

	private final byte[] secret;

	ClientIp(@Value("${questiverso.proxy.secret:}") String secret) {
		this.secret = secret.isBlank() ? null : secret.getBytes(StandardCharsets.UTF_8);
	}

	public String of(HttpServletRequest request) {
		if (secret != null) {
			String offered = request.getHeader(SECRET_HEADER);
			String address = request.getHeader(IP_HEADER);
			if (offered != null && MessageDigest.isEqual(secret, offered.getBytes(StandardCharsets.UTF_8)) && address != null
					&& ADDRESS.matcher(address.strip()).matches()) {
				return address.strip();
			}
		}
		return request.getRemoteAddr();
	}

}
