package ma.marocsphere.modules.users.models;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.database.Collections;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * One account: the login and the common identity (ADR-001 § 1). Role-specific data lives in a
 * profile collection pointing here with {@code userId} (ADR-001 D-2). One role per account (D-36).
 *
 * <p>A plain class, not a record: an account changes over its life (status, last login,
 * password), and Spring Data's auditing sets the timestamps in place.
 */
@Document(Collections.USERS)
public class User {

	@Id
	private String id;

	/** Stored lowercase and trimmed (see {@link #normaliseEmail}). Unique index (M0002). */
	private String email;

	/** When the person proved that this address is theirs (launch plan P1.4, D-84); null: not yet. */
	private Instant emailVerifiedAt;

	/** BCrypt. Never serialised into a response. */
	private String passwordHash;

	private Role role;

	private UserStatus status = UserStatus.ENABLED;

	private String firstName;

	private String lastName;

	private String phone;

	private String nationality;

	/** BCP-47 tag: {@code fr}, {@code en}, {@code ar}. */
	private String preferredLanguage;

	/** R2 object key, never a URL (ADR-001 D-1). */
	private String avatarKey;

	/** Tokens issued before this instant are refused (revoke-all, like jovi-mall). */
	private Instant passwordChangedAt;

	/**
	 * Set when the mail server said this address does not exist (launch plan P1.1, D-79): no mail is
	 * sent to it until staff clear the mark or the address changes. Null: mail is sent.
	 */
	private Instant emailUndeliverableAt;

	private UndeliverableReason emailUndeliverableReason;

	/** The mails this person switched off (D-78); empty or missing: every mail is sent. */
	private Set<EmailTopic> emailTopicsOff;

	private Instant suspendedAt;

	private String suspendedReason;

	private Instant closedAt;

	private Instant lastLoginAt;

	/**
	 * Staff only (3.10, D-64): permission codes granted on top of the level's defaults, and defaults
	 * revoked. Only the differences are stored, so a level's defaults can change in the code.
	 */
	private List<String> permissionGrants = new ArrayList<>();

	private List<String> permissionRevocations = new ArrayList<>();

	@CreatedDate
	private Instant createdAt;

	@LastModifiedDate
	private Instant updatedAt;

	public static String normaliseEmail(String email) {
		return email == null ? null : email.trim().toLowerCase(java.util.Locale.ROOT);
	}

	public boolean isEnabled() {
		return status == UserStatus.ENABLED;
	}

	public String getId() {
		return id;
	}

	public void setId(String id) {
		this.id = id;
	}

	public String getEmail() {
		return email;
	}

	/** A new address starts unconfirmed, and without the "undeliverable" mark of the old one. */
	public void setEmail(String email) {
		String normalised = normaliseEmail(email);
		if (!Objects.equals(normalised, this.email)) {
			this.emailUndeliverableAt = null;
			this.emailUndeliverableReason = null;
			this.emailVerifiedAt = null;
		}
		this.email = normalised;
	}

	public Instant getEmailVerifiedAt() {
		return emailVerifiedAt;
	}

	public void setEmailVerifiedAt(Instant emailVerifiedAt) {
		this.emailVerifiedAt = emailVerifiedAt;
	}

	public Instant getEmailUndeliverableAt() {
		return emailUndeliverableAt;
	}

	public UndeliverableReason getEmailUndeliverableReason() {
		return emailUndeliverableReason;
	}

	/** Whether they want the mails of this topic. */
	public boolean receives(EmailTopic topic) {
		return emailTopicsOff == null || !emailTopicsOff.contains(topic);
	}

	public void setEmailTopicsOff(Set<EmailTopic> emailTopicsOff) {
		this.emailTopicsOff = emailTopicsOff;
	}

	public String getPasswordHash() {
		return passwordHash;
	}

	public void setPasswordHash(String passwordHash) {
		this.passwordHash = passwordHash;
	}

	public Role getRole() {
		return role;
	}

	public void setRole(Role role) {
		this.role = role;
	}

	public UserStatus getStatus() {
		return status;
	}

	public void setStatus(UserStatus status) {
		this.status = status;
	}

	public String getFirstName() {
		return firstName;
	}

	public void setFirstName(String firstName) {
		this.firstName = firstName;
	}

	public String getLastName() {
		return lastName;
	}

	public void setLastName(String lastName) {
		this.lastName = lastName;
	}

	public String getPhone() {
		return phone;
	}

	public void setPhone(String phone) {
		this.phone = phone;
	}

	public String getNationality() {
		return nationality;
	}

	public void setNationality(String nationality) {
		this.nationality = nationality;
	}

	public String getPreferredLanguage() {
		return preferredLanguage;
	}

	public void setPreferredLanguage(String preferredLanguage) {
		this.preferredLanguage = preferredLanguage;
	}

	public String getAvatarKey() {
		return avatarKey;
	}

	public void setAvatarKey(String avatarKey) {
		this.avatarKey = avatarKey;
	}

	public Instant getPasswordChangedAt() {
		return passwordChangedAt;
	}

	public void setPasswordChangedAt(Instant passwordChangedAt) {
		this.passwordChangedAt = passwordChangedAt;
	}

	public Instant getSuspendedAt() {
		return suspendedAt;
	}

	public void setSuspendedAt(Instant suspendedAt) {
		this.suspendedAt = suspendedAt;
	}

	public String getSuspendedReason() {
		return suspendedReason;
	}

	public void setSuspendedReason(String suspendedReason) {
		this.suspendedReason = suspendedReason;
	}

	public Instant getClosedAt() {
		return closedAt;
	}

	public void setClosedAt(Instant closedAt) {
		this.closedAt = closedAt;
	}

	public Instant getLastLoginAt() {
		return lastLoginAt;
	}

	public void setLastLoginAt(Instant lastLoginAt) {
		this.lastLoginAt = lastLoginAt;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	/**
	 * Only for an account whose id is chosen before the insert (sign-up does, so the cooperative
	 * it creates can name its creator). Auditing fills {@code createdAt} only when the id is null.
	 */
	public void setCreatedAt(Instant createdAt) {
		this.createdAt = createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}

	public List<String> getPermissionGrants() {
		return permissionGrants == null ? List.of() : permissionGrants;
	}

	public void setPermissionGrants(List<String> permissionGrants) {
		this.permissionGrants = new ArrayList<>(permissionGrants);
	}

	public List<String> getPermissionRevocations() {
		return permissionRevocations == null ? List.of() : permissionRevocations;
	}

	public void setPermissionRevocations(List<String> permissionRevocations) {
		this.permissionRevocations = new ArrayList<>(permissionRevocations);
	}
}
