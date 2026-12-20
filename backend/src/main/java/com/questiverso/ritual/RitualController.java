package com.questiverso.ritual;

import java.time.LocalDate;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.questiverso.auth.AuthenticatedUser;

import jakarta.validation.Valid;

@RestController
class RitualController {

	private final RitualService rituals;

	RitualController(RitualService rituals) {
		this.rituals = rituals;
	}

	@GetMapping("/api/rituals/today")
	TodayResponse today() {
		return rituals.today();
	}

	@GetMapping("/api/rituals/daily")
	List<DailyQuestion> daily(@RequestParam(required = false) LocalDate before) {
		return rituals.dailyArchive(before);
	}

	@GetMapping("/api/rituals/weekly")
	List<WeeklyAnswer> weekly(@RequestParam(required = false) LocalDate before) {
		return rituals.weeklyArchive(before);
	}

	@GetMapping("/api/mod/daily")
	List<PlannedDay> plan(@AuthenticationPrincipal AuthenticatedUser user) {
		return rituals.plan(user.getId());
	}

	@PutMapping("/api/mod/daily/{day}")
	PlannedDay choose(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable LocalDate day,
			@Valid @RequestBody PickDailyRequest request) {
		return rituals.choose(user.getId(), day, request.questId());
	}

	@DeleteMapping("/api/mod/daily/{day}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void forget(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable LocalDate day) {
		rituals.forget(user.getId(), day);
	}

}
