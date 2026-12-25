package com.questiverso.settings;

import java.util.List;
import java.util.Map;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.questiverso.auth.AuthenticatedUser;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

@RestController
class SettingsController {

	private final SiteSettings settings;

	private final SettingsService service;

	SettingsController(SiteSettings settings, SettingsService service) {
		this.settings = settings;
		this.service = service;
	}

	@GetMapping("/api/settings")
	Map<String, Boolean> flags() {
		return settings.flags();
	}

	@GetMapping("/api/mod/settings")
	List<SiteSettings.SettingState> states(@AuthenticationPrincipal AuthenticatedUser admin) {
		return service.states(admin.getId());
	}

	@PutMapping("/api/mod/settings/{key}")
	List<SiteSettings.SettingState> change(@AuthenticationPrincipal AuthenticatedUser admin, @PathVariable String key,
			@Valid @RequestBody ChangeSettingRequest request) {
		return service.change(admin.getId(), key, request.enabled());
	}

	record ChangeSettingRequest(@NotNull(message = "Diga se fica ligado ou desligado") Boolean enabled) {
	}

}
