package com.questiverso.auth;

import java.time.Clock;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.questiverso.config.InvalidFieldException;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

@RestController
@RequestMapping("/api/auth")
class GuardianController {

	private static final String EXPIRED = "Este link expirou ou já foi usado";

	private final GuardianConsents guardians;

	private final MinorsPolicy minors;

	private final Clock clock;

	GuardianController(GuardianConsents guardians, MinorsPolicy minors, Clock clock) {
		this.guardians = guardians;
		this.minors = minors;
		this.clock = clock;
	}

	@GetMapping("/registration-rules")
	Rules rules() {
		return new Rules(minors.minimumAge(), minors.enabled());
	}

	@GetMapping("/guardian")
	Request read(@RequestParam String token) {
		return guardians.find(token, clock.instant())
			.map(pending -> new Request(pending.childName(), pending.guardianName()))
			.orElseThrow(() -> new InvalidFieldException(HttpStatus.BAD_REQUEST, "token", EXPIRED));
	}

	@PostMapping("/guardian")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void decide(@Valid @RequestBody Decision decision) {
		if (!guardians.decide(decision.token(), decision.consent(), clock.instant())) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "token", EXPIRED);
		}
	}

	record Rules(int minimumAge, boolean minorsEnabled) {
	}

	record Request(String childName, String guardianName) {
	}

	record Decision(@NotBlank(message = EXPIRED) String token, @NotNull(message = "Escolha autorizar ou recusar") Boolean consent) {
	}

}
