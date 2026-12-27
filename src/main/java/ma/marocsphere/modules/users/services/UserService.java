package ma.marocsphere.modules.users.services;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import ma.marocsphere.core.auth.PasswordConfig;
import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.database.Transactions;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.modules.users.dto.AccountFields;
import ma.marocsphere.modules.users.dto.NewAccountFields;
import ma.marocsphere.modules.users.models.EmailTopic;
import ma.marocsphere.modules.users.models.UndeliverableReason;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.models.UserStatus;
import ma.marocsphere.modules.users.repositories.UserRepository;
import org.bson.types.ObjectId;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationEventPublisher;
import ma.marocsphere.modules.users.events.AccountCreated;
import ma.marocsphere.modules.users.events.AccountEnabledChanged;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Accounts: create (with their profile), read, edit, suspend, close and anonymise (D-38), and the
 * main admin (D-33). Every change of status goes through here, so the profiles stay in step
 * ({@link AccountProfile#onAccountEnabledChanged}).
 *
 * <p>A save replaces the whole user, so a change reads it in the transaction that saves it, and runs again when
 * another change won: otherwise it would bring back what it had read, such as a password replaced meanwhile (D-83).
 */
@Service
public class UserService {

	/** Minimum for every staff password, whichever way it is set (D-83); everyone else's is 8 (see {@code RegisterRequest}). */
	public static final int STAFF_PASSWORD_MIN = 12;

	private final UserRepository users;
	/** Looked up lazily: the profile services also depend on this one. */
	private final ObjectProvider<AccountProfile> profiles;
	private final PasswordEncoder passwords;
	private final MongoTemplate mongo;
	private final TransactionTemplate tx;
	private final Transactions transactions;

	private final ApplicationEventPublisher events;

	public UserService(UserRepository users, ObjectProvider<AccountProfile> profiles, PasswordEncoder passwords,
			MongoTemplate mongo, PlatformTransactionManager transactionManager, Transactions transactions,
			ApplicationEventPublisher events) {
		this.events = events;
		this.users = users;
		this.profiles = profiles;
		this.passwords = passwords;
		this.mongo = mongo;
		this.tx = new TransactionTemplate(transactionManager);
		this.transactions = transactions;
	}

	// ── Read ─────────────────────────────────────────────────────────────────

	public Optional<User> findById(String id) {
		if (id == null || !ObjectId.isValid(id)) {
			return Optional.empty();
		}
		return users.findById(id);
	}

	/** The user behind a valid token. The token check already refused missing or disabled accounts. */
	public User requireById(String id) {
		return findById(id).orElseThrow(() -> new AppException(ErrorCode.AUTH_TOKEN_REVOKED));
	}

	/** The account behind a profile; a profile always has one. */
	public User requireAccountOf(String userId) {
		return findById(userId).orElseThrow(() -> new IllegalStateException("profile without account: " + userId));
	}

	public Map<String, User> findByIds(Collection<String> ids) {
		return users.findAllById(ids.stream().filter(ObjectId::isValid).distinct().toList())
			.stream()
			.collect(Collectors.toMap(User::getId, Function.identity()));
	}

	/** The id of the user's role profile ({@code clients}, {@code artisans}, …), if that role has one. */
	public Optional<String> profileId(User user) {
		return profileOf(user.getRole()).flatMap(p -> p.profileId(user.getId()));
	}

	/**
	 * The admin lists (3.2): accounts of one role, in {@code pageable}'s order, of one status
	 * (default: every status but CLOSED, whose rows are anonymised noise) and matching {@code q}
	 * (part of the email, first or last name, any case). Uses the {@code role_status_createdAt}
	 * index.
	 */
	public Page<User> page(Role role, UserStatus status, String q, Pageable pageable) {
		return page(List.of(role), status, q, pageable);
	}

	/** The same, over several roles (the staff list, 3.10). */
	public Page<User> page(Collection<Role> roles, UserStatus status, String q, Pageable pageable) {
		Criteria criteria = Criteria.where("role").in(roles);
		if (status != null) {
			criteria = criteria.and("status").is(status);
		}
		else {
			criteria = criteria.and("status").ne(UserStatus.CLOSED);
		}
		if (q != null && !q.isBlank()) {
			Pattern p = Pattern.compile(Pattern.quote(q.trim()), Pattern.CASE_INSENSITIVE);
			criteria = criteria.orOperator(Criteria.where("email").regex(p), Criteria.where("firstName").regex(p),
					Criteria.where("lastName").regex(p));
		}
		Query countQuery = Query.query(criteria);
		Query query = Query.query(criteria).with(pageable);
		List<User> content = mongo.find(query, User.class);
		return PageableExecutionUtils.getPage(content, pageable,
				() -> mongo.count(countQuery, User.class));
	}

	// ── Create ───────────────────────────────────────────────────────────────

	/**
	 * A new, enabled account, not saved yet. The id is chosen now, so the profile (and a
	 * cooperative typed at sign-up) can point at it before the insert.
	 *
	 * @param rawPassword null for an account that cannot sign in (DMC)
	 */
	public User newUser(String email, String rawPassword, Role role, AccountFields fields) {
		if (rawPassword != null && !PasswordConfig.fitsBcrypt(rawPassword)) {
			throw invalidField("password", "Password must be at most 72 bytes");
		}
		User user = new User();
		user.setId(new ObjectId().toHexString());
		user.setCreatedAt(Instant.now());
		user.setEmail(email);
		user.setPasswordHash(rawPassword == null ? null : passwords.encode(rawPassword));
		user.setRole(role);
		user.setStatus(UserStatus.ENABLED);
		// Whoever creates a staff account knows the address; everyone else confirms theirs (D-84).
		user.setEmailVerifiedAt(role.isStaff() ? user.getCreatedAt() : null);
		apply(user, fields);
		return user;
	}

	/**
	 * Inserts the account and runs {@code createProfile} in the same transaction: both exist, or
	 * neither does. {@link AccountCreated} is told in it.
	 *
	 * @throws AppException AUTH_EMAIL_TAKEN when another account has this email
	 */
	public void insertWithProfile(User user, Runnable createProfile) {
		requireFreeEmail(user.getEmail());
		try {
			transactions.write(() -> {
				users.insert(user);
				createProfile.run();
				events.publishEvent(new AccountCreated(user.getId()));
				return null;
			});
		}
		catch (DuplicateKeyException taken) {
			throw new AppException(ErrorCode.AUTH_EMAIL_TAKEN);
		}
		catch (DataAccessException e) {
			// Two creations with the same email at the same instant: the loser's transaction fails
			// with a write conflict rather than a duplicate key.
			if (users.existsByEmail(user.getEmail())) {
				throw new AppException(ErrorCode.AUTH_EMAIL_TAKEN);
			}
			throw e;
		}
	}

	/** An account created by an admin (D-51): it needs a password unless its role cannot sign in. */
	public User newUserByAdmin(NewAccountFields fields, Role role) {
		boolean signsIn = role != Role.DMC;
		if (signsIn && (fields.password() == null || fields.password().isBlank())) {
			throw invalidField("account.password", "Password is required");
		}
		if (signsIn) {
			requireLongEnough(role, fields.password(), "account.password");
		}
		return newUser(User.normaliseEmail(fields.email()), signsIn ? fields.password() : null, role,
				fields.identity());
	}

	// ── Edit ─────────────────────────────────────────────────────────────────

	/** Replaces the identity fields (names, phone, nationality, language). */
	public User updateIdentity(String userId, AccountFields fields) {
		return transactions.writeAgainOnConflict(() -> {
			User user = requireOpen(userId);
			apply(user, fields);
			return users.save(user);
		});
	}

	/** Suspends the account: its sessions end at once and its public profile is hidden. */
	public User suspend(String userId, String reason) {
		return transactions.writeAgainOnConflict(() -> {
			User user = requireOpen(userId);
			user.setStatus(UserStatus.SUSPENDED);
			user.setSuspendedAt(Instant.now());
			user.setSuspendedReason(reason == null || reason.isBlank() ? null : reason.trim());
			User saved = users.save(user);
			profileOf(user.getRole()).ifPresent(p -> p.onAccountEnabledChanged(userId, false));
			events.publishEvent(new AccountEnabledChanged(userId, user.getRole(), false));
			return saved;
		});
	}

	public User reactivate(String userId) {
		return transactions.writeAgainOnConflict(() -> {
			User user = requireOpen(userId);
			user.setStatus(UserStatus.ENABLED);
			user.setSuspendedAt(null);
			user.setSuspendedReason(null);
			User saved = users.save(user);
			profileOf(user.getRole()).ifPresent(p -> p.onAccountEnabledChanged(userId, true));
			events.publishEvent(new AccountEnabledChanged(userId, user.getRole(), true));
			return saved;
		});
	}

	/**
	 * Closes the account and removes what identifies the person (D-38, like wi-mall ADR-A02).
	 * Their orders, bookings, payouts and reviews stay and keep pointing to the same ids. Every
	 * open session ends at once (the token check refuses a CLOSED account). Cannot be undone.
	 * Closing a closed account does nothing.
	 *
	 * <p>Called by the admin DELETE endpoints on clients, artisans, guides and DMCs (3.2). A hard
	 * delete of an account with no history waits until history exists (orders, bookings: D-51).
	 */
	public void closeAndAnonymise(String userId) {
		User user = findById(userId).orElseThrow(() -> new AppException(ErrorCode.NOT_FOUND, "User not found"));
		if (user.getStatus() == UserStatus.CLOSED) {
			return;
		}
		Instant now = Instant.now();
		tx.executeWithoutResult(status -> {
			user.setStatus(UserStatus.CLOSED);
			user.setClosedAt(now);
			// Keeps the unique index happy and frees the real address for a new account.
			user.setEmail("closed+" + user.getId() + "@closed.invalid");
			user.setPasswordHash(null);
			user.setPasswordChangedAt(now);
			user.setFirstName(null);
			user.setLastName(null);
			user.setPhone(null);
			user.setNationality(null);
			// The R2 object itself is deleted once uploads exist (3.3).
			user.setAvatarKey(null);
			user.setEmailTopicsOff(null);
			user.setSuspendedReason(null);
			users.save(user);
			profileOf(user.getRole()).ifPresent(p -> p.anonymise(user.getId()));
			events.publishEvent(new AccountEnabledChanged(user.getId(), user.getRole(), false));
		});
	}

	/**
	 * Sets a new password and ends every session opened until now.
	 *
	 * <p>A token's {@code iat} has whole seconds, so the change is recorded at the start of the
	 * <em>next</em> second: every token issued so far is older, including one issued earlier in
	 * this same second. The new session must be issued at the returned instant.
	 *
	 * <p>Call it in a transaction, with the user read in it (see {@code PasswordChanges}).
	 *
	 * @return when the change counts from: issue the new session's token at this time
	 */
	public Instant setPassword(User user, String rawPassword) {
		requireLongEnough(user.getRole(), rawPassword, "newPassword");
		if (!PasswordConfig.fitsBcrypt(rawPassword)) {
			throw invalidField("newPassword", "Password must be at most 72 bytes");
		}
		Instant changedAt = Instant.now().truncatedTo(ChronoUnit.SECONDS).plusSeconds(1);
		user.setPasswordHash(passwords.encode(rawPassword));
		user.setPasswordChangedAt(changedAt);
		users.save(user);
		return changedAt;
	}

	/** The staff minimum; the 8 characters of everyone are checked on the request bodies. */
	private static void requireLongEnough(Role role, String rawPassword, String field) {
		if (role.isStaff() && rawPassword.length() < STAFF_PASSWORD_MIN) {
			throw invalidField(field, "A staff password is at least " + STAFF_PASSWORD_MIN + " characters");
		}
	}

	public boolean passwordMatches(User user, String rawPassword) {
		return user.getPasswordHash() != null && passwords.matches(rawPassword, user.getPasswordHash());
	}

	/** A staff member's permission matrix (3.10): only the differences from the level's defaults. */
	public User setPermissions(String userId, List<String> grants, List<String> revocations) {
		return transactions.writeAgainOnConflict(() -> {
			User user = requireOpen(userId);
			user.setPermissionGrants(grants);
			user.setPermissionRevocations(revocations);
			return users.save(user);
		});
	}

	/**
	 * For a transaction that writes elsewhere what depends on this account (a link by mail): it writes the account
	 * too, so MongoDB refuses it when the account changed since it was read, and
	 * {@link Transactions#writeAgainOnConflict} runs it again on the new state.
	 */
	public void runAgainIfChanged(User user) {
		mongo.updateFirst(Query.query(Criteria.where("_id").is(user.getId())), Update.update("updatedAt", Instant.now()),
				User.class);
	}

	// ── Confirmed addresses (launch plan P1.4, D-84) ─────────────────────────

	/** @throws AppException EMAIL_NOT_VERIFIED while the address is not confirmed */
	public void requireConfirmedEmail(String userId) {
		if (requireById(userId).getEmailVerifiedAt() == null) {
			throw new AppException(ErrorCode.EMAIL_NOT_VERIFIED);
		}
	}

	/**
	 * Confirms this address of an open account. The first date is kept.
	 *
	 * @return false when the account is closed, gone, or has another address now
	 */
	public boolean confirmEmail(String userId, String email, Instant at) {
		Criteria account = byEmail(email).and("_id").is(userId).and("status").ne(UserStatus.CLOSED);
		mongo.updateFirst(Query.query(account).addCriteria(Criteria.where("emailVerifiedAt").is(null)),
				Update.update("emailVerifiedAt", at), User.class);
		return mongo.exists(Query.query(account), User.class);
	}

	/** The same by hand, for whatever address the account has. */
	public User confirmEmailByHand(String userId, Instant at) {
		User user = requireOpen(userId);
		confirmEmail(userId, user.getEmail(), at);
		return requireOpen(userId);
	}

	/** @throws AppException AUTH_EMAIL_TAKEN when an account has this address ({@link User#normaliseEmail normalised}) */
	public void requireFreeEmail(String email) {
		if (users.existsByEmail(email)) {
			throw new AppException(ErrorCode.AUTH_EMAIL_TAKEN);
		}
	}

	/**
	 * Gives the account another address, which its owner has just proved is theirs (D-86). Call it in a
	 * transaction, with the user read in it.
	 */
	public User changeEmail(User user, String newEmail, Instant confirmedAt) {
		requireFreeEmail(newEmail);
		user.setEmail(newEmail);
		user.setEmailVerifiedAt(confirmedAt);
		try {
			return users.save(user);
		}
		catch (DuplicateKeyException taken) {
			throw new AppException(ErrorCode.AUTH_EMAIL_TAKEN);
		}
	}

	// ── Undeliverable addresses (launch plan P1.1, D-79) ─────────────────────

	/** Whether an account with this address is marked: no mail may be sent to it. */
	public boolean isEmailUndeliverable(String email) {
		return mongo.exists(Query.query(byEmail(email).and("emailUndeliverableAt").ne(null)), User.class);
	}

	/** Marks the account that has this address now, if any. The first mark is kept. */
	public void markEmailUndeliverable(String email, UndeliverableReason reason, Instant at) {
		mongo.updateFirst(Query.query(byEmail(email).and("emailUndeliverableAt").is(null)),
				Update.update("emailUndeliverableAt", at).set("emailUndeliverableReason", reason), User.class);
	}

	/** Mail is sent to the account again. Clearing an account without a mark changes nothing. */
	public User clearEmailUndeliverable(String userId) {
		requireOpen(userId);
		mongo.updateFirst(Query.query(Criteria.where("_id").is(userId)),
				new Update().unset("emailUndeliverableAt").unset("emailUndeliverableReason"), User.class);
		return requireOpen(userId);
	}

	// ── Mails switched off (launch plan P1.2, D-78) ──────────────────────────

	/** Replaces the topics this person switched off. */
	public User setEmailTopicsOff(String userId, Set<EmailTopic> off) {
		requireOpen(userId);
		mongo.updateFirst(Query.query(Criteria.where("_id").is(userId)), off.isEmpty()
				? new Update().unset("emailTopicsOff") : Update.update("emailTopicsOff", off), User.class);
		return requireOpen(userId);
	}

	/** Switches one more topic off. @return false when there is no such open account */
	public boolean addEmailTopicOff(String userId, EmailTopic topic) {
		return mongo.updateFirst(
				Query.query(Criteria.where("_id").is(userId).and("status").ne(UserStatus.CLOSED)),
				new Update().addToSet("emailTopicsOff", topic), User.class).getMatchedCount() > 0;
	}

	private static Criteria byEmail(String email) {
		return Criteria.where("email").is(User.normaliseEmail(email));
	}

	// ── Main admin (D-33) ────────────────────────────────────────────────────

	public enum MainAdminResult {
		CREATED,
		/** A SUPER_ADMIN already exists (create-main): nothing done, so the command is safe to re-run. */
		ADMIN_EXISTS,
		EMAIL_TAKEN,
		PASSWORD_TOO_SHORT,
		PASSWORD_TOO_LONG,
		EMAIL_INVALID
	}

	/**
	 * Creates the first SUPER_ADMIN account (D-33: production starts with nothing else; D-64: the main
	 * admin is level 1). Refuses when a SUPER_ADMIN already exists: later ones are created by a
	 * SUPER_ADMIN (3.10).
	 */
	public MainAdminResult createMainAdmin(String email, String password) {
		return createFromServer(Role.SUPER_ADMIN, email, password, "Main", "Admin", true);
	}

	/**
	 * A DEVELOPER account (level 0, D-64): only from the server command line, never the API. Several
	 * may exist, so this never refuses because one does.
	 */
	public MainAdminResult createDeveloper(String email, String password) {
		return createFromServer(Role.DEVELOPER, email, password, "Developer", "MarocSphere", false);
	}

	private MainAdminResult createFromServer(Role role, String email, String password, String firstName,
			String lastName, boolean onlyTheFirst) {
		String normalised = User.normaliseEmail(email);
		if (normalised == null || !normalised.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
			return MainAdminResult.EMAIL_INVALID;
		}
		if (password == null || password.length() < STAFF_PASSWORD_MIN) {
			return MainAdminResult.PASSWORD_TOO_SHORT;
		}
		if (!PasswordConfig.fitsBcrypt(password)) {
			return MainAdminResult.PASSWORD_TOO_LONG;
		}
		if (onlyTheFirst && users.existsByRole(role)) {
			return MainAdminResult.ADMIN_EXISTS;
		}
		if (users.existsByEmail(normalised)) {
			return MainAdminResult.EMAIL_TAKEN;
		}
		users.insert(newUser(normalised, password, role, new AccountFields(firstName, lastName, null, null, "fr")));
		return MainAdminResult.CREATED;
	}

	// ── Helpers ──────────────────────────────────────────────────────────────

	private User requireOpen(String userId) {
		User user = findById(userId).orElseThrow(() -> new AppException(ErrorCode.NOT_FOUND, "User not found"));
		if (user.getStatus() == UserStatus.CLOSED) {
			throw new AppException(ErrorCode.ACCOUNT_CLOSED);
		}
		return user;
	}

	private Optional<AccountProfile> profileOf(Role role) {
		return profiles.orderedStream().filter(p -> p.role() == role).findFirst();
	}

	private static void apply(User user, AccountFields fields) {
		user.setFirstName(fields.firstName().trim());
		user.setLastName(fields.lastName().trim());
		user.setPhone(blankToNull(fields.phone()));
		user.setNationality(blankToNull(fields.nationality()));
		user.setPreferredLanguage(fields.preferredLanguage() == null ? "fr" : fields.preferredLanguage());
	}

	public static AppException invalidField(String field, String message) {
		return new AppException(ErrorCode.VALIDATION_ERROR, ErrorCode.VALIDATION_ERROR.defaultMessage(),
				Map.of("fields", Map.of(field, message)));
	}

	/** An id the caller sent, or 400 {@code VALIDATION_ERROR} on its field (the lists' filters). */
	public static String validId(String id, String field) {
		if (id == null || !ObjectId.isValid(id)) {
			throw invalidField(field, "Not a valid id");
		}
		return id;
	}

	private static String blankToNull(String s) {
		return s == null || s.isBlank() ? null : s.trim();
	}
}
