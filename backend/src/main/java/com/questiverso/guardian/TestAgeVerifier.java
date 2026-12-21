package com.questiverso.guardian;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

class TestAgeVerifier implements AgeVerifier {

	@Override
	public String name() {
		return "test";
	}

	@Override
	public boolean available() {
		return true;
	}

	@Override
	public boolean forTestsOnly() {
		return true;
	}

	@Override
	public Started start(UUID checkId, URI returnTo) {
		String path = returnTo.getRawPath() + (returnTo.getRawQuery() == null ? "" : "?" + returnTo.getRawQuery());
		String back = URLEncoder.encode(path, StandardCharsets.UTF_8);
		return new Started("test-" + checkId,
				URI.create("/verificar-idade/teste?sessao=" + checkId + "&voltar=" + back));
	}

	@Override
	public Optional<Outcome> read(Map<String, String> headers, String body) {
		return Optional.empty();
	}

}
