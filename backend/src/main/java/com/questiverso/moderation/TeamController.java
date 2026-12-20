package com.questiverso.moderation;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.questiverso.auth.AuthenticatedUser;

import jakarta.validation.Valid;

@RestController
class TeamController {

	private final TeamService team;

	TeamController(TeamService team) {
		this.team = team;
	}

	@GetMapping("/api/mod/team")
	List<TeamMember> team(@AuthenticationPrincipal AuthenticatedUser admin) {
		return team.team(admin.getId());
	}

	@PutMapping("/api/mod/team/{username}")
	TeamMember changeRole(@AuthenticationPrincipal AuthenticatedUser admin, @PathVariable String username,
			@Valid @RequestBody ChangeRoleRequest request) {
		return team.changeRole(admin.getId(), username, request.role());
	}

}
