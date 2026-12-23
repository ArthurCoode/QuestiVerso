package com.questiverso.auth;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.session.web.http.CookieSerializer.CookieValue;
import org.springframework.session.web.http.DefaultCookieSerializer;

class SessionCookieConfigTests {

	@Test
	void theCookieCoversTheWholeDomainWhenOneIsSet() {
		assertThat(cookieWith("questiverso.com.br")).contains("Domain=questiverso.com.br");
	}

	@Test
	void theCookieStaysOnItsOwnAddressWithoutADomain() {
		assertThat(cookieWith("")).doesNotContain("Domain=");
		assertThat(cookieWith("   ")).doesNotContain("Domain=");
	}

	private static String cookieWith(String domain) {
		DefaultCookieSerializer serializer = new DefaultCookieSerializer();
		new SessionCookieConfig().sessionCookieDomain(domain).customize(serializer);
		MockHttpServletRequest request = new MockHttpServletRequest();
		MockHttpServletResponse response = new MockHttpServletResponse();
		serializer.writeCookieValue(new CookieValue(request, response, "valor"));
		return response.getHeader("Set-Cookie");
	}

}
