package com.questiverso.guardian;

import java.net.URI;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

class UnavailableAgeVerifier implements AgeVerifier {

	@Override
	public String name() {
		return "none";
	}

	@Override
	public boolean available() {
		return false;
	}

	@Override
	public boolean forTestsOnly() {
		return false;
	}

	@Override
	public Started start(UUID checkId, URI returnTo) {
		throw new IllegalStateException("Age verification is not configured");
	}

	@Override
	public Optional<Outcome> read(Map<String, String> headers, String body) {
		return Optional.empty();
	}

}
