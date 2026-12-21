package com.questiverso.guardian;

import java.net.URI;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public interface AgeVerifier {

	String name();

	boolean available();

	boolean forTestsOnly();

	Started start(UUID checkId, URI returnTo);

	Optional<Outcome> read(Map<String, String> headers, String body);

	record Started(String reference, URI redirect) {
	}

	record Outcome(String reference, boolean verified, Boolean adult) {
	}

}
