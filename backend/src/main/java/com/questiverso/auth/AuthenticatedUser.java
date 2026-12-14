package com.questiverso.auth;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import com.questiverso.user.User;

public class AuthenticatedUser implements UserDetails, CredentialsContainer {

	private static final long serialVersionUID = 1L;

	private final UUID id;

	private String passwordHash;

	AuthenticatedUser(User user) {
		this.id = user.getId();
		this.passwordHash = user.getPasswordHash();
	}

	public UUID getId() {
		return id;
	}

	@Override
	public String getUsername() {
		return id.toString();
	}

	@Override
	public String getPassword() {
		return passwordHash;
	}

	@Override
	public Collection<? extends GrantedAuthority> getAuthorities() {
		return List.of();
	}

	@Override
	public void eraseCredentials() {
		passwordHash = null;
	}

}
