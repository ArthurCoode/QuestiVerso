package com.questiverso.settings;

import java.util.List;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.questiverso.config.ForbiddenException;
import com.questiverso.config.NotFoundException;
import com.questiverso.user.User;
import com.questiverso.user.UserRepository;

@Service
class SettingsService {

	private final SiteSettings settings;

	private final UserRepository users;

	private final ApplicationEventPublisher events;

	SettingsService(SiteSettings settings, UserRepository users, ApplicationEventPublisher events) {
		this.settings = settings;
		this.users = users;
		this.events = events;
	}

	@Transactional(readOnly = true)
	List<SiteSettings.SettingState> states(UUID adminId) {
		requireAdmin(adminId);
		return settings.states();
	}

	@Transactional
	List<SiteSettings.SettingState> change(UUID adminId, String key, boolean enabled) {
		requireAdmin(adminId);
		Setting setting = Setting.of(key).orElseThrow(() -> new NotFoundException("Configuração não encontrada"));
		if (settings.on(setting) != enabled) {
			settings.record(setting, enabled, adminId);
			events.publishEvent(new SettingChanged(setting, enabled));
		}
		return settings.states();
	}

	private void requireAdmin(UUID userId) {
		users.findById(userId)
			.filter(User::isAdmin)
			.orElseThrow(() -> new ForbiddenException("Só a administração pode mudar as configurações do site"));
	}

}
