package com.questiverso.user;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import org.hibernate.annotations.UuidGenerator;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "users")
public class User {

	@Id
	@GeneratedValue
	@UuidGenerator(style = UuidGenerator.Style.VERSION_7)
	private UUID id;

	@Column(nullable = false, length = 30)
	private String username;

	@Column(nullable = false)
	private String email;

	@Column(nullable = false)
	private String passwordHash;

	@Column(nullable = false, length = 60)
	private String displayName;

	@Column(nullable = false)
	private LocalDate birthDate;

	@Column(length = 300)
	private String bio;

	private Instant suspendedUntil;

	protected User() {
	}

	public User(String username, String email, String passwordHash, String displayName, LocalDate birthDate) {
		this.username = username;
		this.email = email;
		this.passwordHash = passwordHash;
		this.displayName = displayName;
		this.birthDate = birthDate;
	}

	public void editProfile(String displayName, String bio) {
		this.displayName = displayName;
		this.bio = bio;
	}

	public boolean isSuspendedAt(Instant moment) {
		return suspendedUntil != null && suspendedUntil.isAfter(moment);
	}

	public UUID getId() {
		return id;
	}

	public String getUsername() {
		return username;
	}

	public String getEmail() {
		return email;
	}

	public String getPasswordHash() {
		return passwordHash;
	}

	public String getDisplayName() {
		return displayName;
	}

	public String getBio() {
		return bio;
	}

}
