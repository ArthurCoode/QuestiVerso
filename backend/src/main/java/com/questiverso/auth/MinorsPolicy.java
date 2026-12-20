package com.questiverso.auth;

import java.time.Clock;
import java.time.LocalDate;
import java.time.Period;
import java.time.ZoneId;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class MinorsPolicy {

	public static final int ADULT_AGE = 18;

	private static final ZoneId BRAZIL = ZoneId.of("America/Sao_Paulo");

	private final boolean enabled;

	private final int minimumAge;

	private final Clock clock;

	MinorsPolicy(@Value("${questiverso.minors.enabled:false}") boolean enabled,
			@Value("${questiverso.minors.minimum-age:16}") int minimumAge, Clock clock) {
		this.enabled = enabled;
		this.minimumAge = enabled ? Math.min(minimumAge, ADULT_AGE) : ADULT_AGE;
		this.clock = clock;
	}

	public boolean enabled() {
		return enabled;
	}

	public int minimumAge() {
		return minimumAge;
	}

	public int ageOf(LocalDate birthDate) {
		return Period.between(birthDate, LocalDate.now(clock.withZone(BRAZIL))).getYears();
	}

	public boolean isMinor(LocalDate birthDate) {
		return birthDate != null && ageOf(birthDate) < ADULT_AGE;
	}

}
