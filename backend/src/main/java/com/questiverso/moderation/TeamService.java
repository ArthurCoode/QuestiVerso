package com.questiverso.moderation;

import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.questiverso.config.ForbiddenException;
import com.questiverso.config.NotFoundException;
import com.questiverso.user.AuthorResponse;
import com.questiverso.user.User;
import com.questiverso.user.UserRepository;

@Service
class TeamService {

	private final UserRepository users;

	private final ModerationLog log;

	private final JdbcClient jdbc;

	TeamService(UserRepository users, ModerationLog log, JdbcClient jdbc) {
		this.users = users;
		this.log = log;
		this.jdbc = jdbc;
	}

	@Transactional(readOnly = true)
	List<TeamMember> team(UUID adminId) {
		requireAdmin(adminId);
		return jdbc.sql("""
				SELECT id, username, display_name, avatar_id, role FROM users
				WHERE role IN ('moderator', 'admin') AND deleted_at IS NULL
				ORDER BY role, lower(username)
				""")
			.query((row, number) -> new TeamMember(AuthorResponse.of(row.getObject(1, UUID.class), row.getString(2),
					row.getString(3), row.getObject(4, UUID.class)), row.getString(5)))
			.list();
	}

	@Transactional
	TeamMember changeRole(UUID adminId, String username, String role) {
		requireAdmin(adminId);
		User person = users.findByUsername(username).orElseThrow(() -> new NotFoundException("Pessoa não encontrada"));
		if (person.getId().equals(adminId)) {
			throw new ForbiddenException("Você não pode mudar o seu próprio papel");
		}
		if (person.isAdmin()) {
			throw new ForbiddenException("O papel de administração só muda direto no banco");
		}
		if (!role.equals(person.getRole())) {
			person.changeRole(role);
			log.record(adminId, "change_role", "user", person.getId(),
					role.equals("moderator") ? "Entrou na moderação" : "Saiu da moderação");
		}
		return new TeamMember(AuthorResponse.from(person), role);
	}

	private void requireAdmin(UUID userId) {
		users.findById(userId)
			.filter(User::isAdmin)
			.orElseThrow(() -> new ForbiddenException("Só a administração pode cuidar da equipe"));
	}

}
