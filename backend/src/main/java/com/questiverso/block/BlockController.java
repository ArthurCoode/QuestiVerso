package com.questiverso.block;

import java.util.List;
import java.util.UUID;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RestController;

import com.questiverso.auth.AuthenticatedUser;
import com.questiverso.config.ForbiddenException;
import com.questiverso.config.NotFoundException;
import com.questiverso.lab.LabModeration;
import com.questiverso.user.AuthorResponse;
import com.questiverso.user.UserRepository;

@RestController
class BlockController {

	private final Blocks blocks;

	private final UserRepository users;

	private final LabModeration labs;

	BlockController(Blocks blocks, UserRepository users, LabModeration labs) {
		this.blocks = blocks;
		this.users = users;
		this.labs = labs;
	}

	@PutMapping("/api/users/{username}/block")
	@Transactional
	BlockResponse block(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String username) {
		UUID target = find(username);
		if (target.equals(user.getId())) {
			throw new ForbiddenException("Você não pode bloquear a si mesmo");
		}
		blocks.add(user.getId(), target);
		labs.separate(user.getId(), target);
		return new BlockResponse(true);
	}

	@DeleteMapping("/api/users/{username}/block")
	@Transactional
	BlockResponse unblock(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String username) {
		blocks.remove(user.getId(), find(username));
		return new BlockResponse(false);
	}

	@GetMapping("/api/me/blocks")
	@Transactional(readOnly = true)
	List<AuthorResponse> list(@AuthenticationPrincipal AuthenticatedUser user) {
		return blocks.blockedBy(user.getId());
	}

	private UUID find(String username) {
		return users.findByUsername(username)
			.orElseThrow(() -> new NotFoundException("Pessoa não encontrada"))
			.getId();
	}

	record BlockResponse(boolean blockedByMe) {
	}

}
