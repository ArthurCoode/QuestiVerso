package com.questiverso.guardian;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.questiverso.auth.AuthenticatedUser;
import com.questiverso.auth.MinorsPolicy;
import com.questiverso.config.ForbiddenException;
import com.questiverso.settings.Setting;
import com.questiverso.settings.SiteSettings;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

@RestController
@RequestMapping("/api/auth")
class InviteController {

	private final GuardianService guardians;

	private final MinorsPolicy minors;

	private final AgeChecks ages;

	private final SiteSettings settings;

	InviteController(GuardianService guardians, MinorsPolicy minors, AgeChecks ages, SiteSettings settings) {
		this.settings = settings;
		this.guardians = guardians;
		this.minors = minors;
		this.ages = ages;
	}

	@GetMapping("/registration-rules")
	Rules rules() {
		return new Rules(minors.minimumAge(), minors.enabled(), ages.available(), settings.on(Setting.REGISTRATION));
	}

	@GetMapping("/guardian")
	GuardianService.InviteView read(@RequestParam String token) {
		return guardians.inviteView(token);
	}

	@PostMapping("/guardian")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void decide(@AuthenticationPrincipal AuthenticatedUser user, @Valid @RequestBody Decision decision) {
		if (!decision.consent()) {
			guardians.refuse(decision.token(), user == null ? null : user.getId());
			return;
		}
		if (user == null) {
			throw new ForbiddenException("Entre na sua conta para autorizar");
		}
		guardians.accept(decision.token(), user.getId());
	}

	record Rules(int minimumAge, boolean minorsEnabled, boolean ageVerification, boolean registrationOpen) {
	}

	record Decision(@NotBlank(message = GuardianService.EXPIRED) String token,
			@NotNull(message = "Escolha autorizar ou recusar") Boolean consent) {
	}

}
