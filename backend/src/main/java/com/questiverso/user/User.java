package com.questiverso.user;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import org.hibernate.annotations.Formula;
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

	private UUID avatarId;

	@Column(nullable = false, insertable = false, length = 10)
	private String role;

	@Column(length = 20)
	private String termsVersion;

	private Instant termsAcceptedAt;

	@Column(insertable = false, updatable = false)
	private Instant deletedAt;

	private Instant emailVerifiedAt;

	@Column(name = "private_profile", nullable = false)
	private boolean privateProfile;

	@Formula("(qv_is_minor(birth_date) AND NOT EXISTS (SELECT 1 FROM guardian_links l WHERE l.minor_id = id AND l.suspended_at IS NULL))")
	private boolean guardianPending;

	@Formula("qv_is_minor(birth_date)")
	private boolean minor;

	@Formula("(EXISTS (SELECT 1 FROM guardian_links l WHERE l.guardian_id = id))")
	private boolean guardian;

	@Column(insertable = false, updatable = false)
	private Instant ageVerifiedAt;

	@Column(insertable = false, updatable = false)
	private Boolean ageVerifiedAdult;

	protected User() {
	}

	public User(String username, String email, String passwordHash, String displayName, LocalDate birthDate) {
		this.username = username;
		this.email = email;
		this.passwordHash = passwordHash;
		this.displayName = displayName;
		this.birthDate = birthDate;
	}

	public void acceptTerms(String version, Instant at) {
		this.termsVersion = version;
		this.termsAcceptedAt = at;
	}

	public boolean hasAcceptedTerms(String version) {
		return version.equals(termsVersion);
	}

	public String getTermsVersion() {
		return termsVersion;
	}

	public Instant getTermsAcceptedAt() {
		return termsAcceptedAt;
	}

	public void verifyEmail(Instant at) {
		if (emailVerifiedAt == null) {
			this.emailVerifiedAt = at;
		}
	}

	public boolean isEmailVerified() {
		return emailVerifiedAt != null;
	}

	public boolean isGuardianPending() {
		return guardianPending;
	}

	public boolean isMinor() {
		return minor;
	}

	public boolean isGuardian() {
		return guardian;
	}

	public boolean isAgeVerified() {
		return ageVerifiedAt != null;
	}

	public boolean isVerifiedAdult() {
		return ageVerifiedAt != null && Boolean.TRUE.equals(ageVerifiedAdult);
	}

	public boolean isPrivateProfile() {
		return privateProfile;
	}

	public void makePrivate(boolean privateProfile) {
		this.privateProfile = privateProfile;
	}

	public LocalDate getBirthDate() {
		return birthDate;
	}

	public boolean isDeleted() {
		return deletedAt != null;
	}

	public void editProfile(String displayName, String bio) {
		this.displayName = displayName;
		this.bio = bio;
	}

	public boolean isSuspendedAt(Instant moment) {
		return suspendedUntil != null && suspendedUntil.isAfter(moment);
	}

	public void changeAvatar(UUID avatarId) {
		this.avatarId = avatarId;
	}

	public UUID getAvatarId() {
		return avatarId;
	}

	public void changePassword(String passwordHash) {
		this.passwordHash = passwordHash;
	}

	public void suspendUntil(Instant until) {
		this.suspendedUntil = until;
	}

	public boolean isModerator() {
		return "moderator".equals(role) || "admin".equals(role);
	}

	public void changeRole(String role) {
		this.role = role;
	}

	public boolean isAdmin() {
		return "admin".equals(role);
	}

	public String getRole() {
		return role;
	}

	public Instant getSuspendedUntil() {
		return suspendedUntil;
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
