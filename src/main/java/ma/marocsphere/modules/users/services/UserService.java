package ma.marocsphere.modules.users.services;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import ma.marocsphere.core.auth.PasswordConfig;
import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.models.UserStatus;
import ma.marocsphere.modules.users.repositories.UserRepository;
import org.bson.types.ObjectId;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Accounts: read, the main admin (D-33), close and anonymise (D-38). */
@Service
public class UserService {

	/** Minimum for the main admin's password; sign-up's minimum is 8 (see {@code RegisterRequest}). */
	public static final int ADMIN_PASSWORD_MIN = 12;

	private final UserRepository users;
	private final List<AccountProfile> profiles;
	private final PasswordEncoder passwords;
	private final TransactionTemplate tx;

	public UserService(UserRepository users, List<AccountProfile> profiles, PasswordEncoder passwords,
			PlatformTransactionManager transactionManager) {
		this.users = users;
		this.profiles = profiles;
		this.passwords = passwords;
		this.tx = new TransactionTemplate(transactionManager);
	}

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

	/** The id of the user's role profile ({@code clients}, {@code artisans}, …), if that role has one. */
	public Optional<String> profileId(User user) {
		return profiles.stream()
			.filter(p -> p.role() == user.getRole())
			.findFirst()
			.flatMap(p -> p.profileId(user.getId()));
	}

	public enum MainAdminResult {
		CREATED,
		/** An ADMIN already exists: nothing done, so the command is safe to re-run. */
		ADMIN_EXISTS,
		EMAIL_TAKEN,
		PASSWORD_TOO_SHORT,
		PASSWORD_TOO_LONG,
		EMAIL_INVALID
	}

	/**
	 * Creates the first ADMIN account (D-33: production starts with nothing else). Refuses when
	 * any ADMIN already exists: later admins are created by an admin (3.10).
	 */
	public MainAdminResult createMainAdmin(String email, String password) {
		String normalised = User.normaliseEmail(email);
		if (normalised == null || !normalised.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
			return MainAdminResult.EMAIL_INVALID;
		}
		if (password == null || password.length() < ADMIN_PASSWORD_MIN) {
			return MainAdminResult.PASSWORD_TOO_SHORT;
		}
		if (!PasswordConfig.fitsBcrypt(password)) {
			return MainAdminResult.PASSWORD_TOO_LONG;
		}
		if (users.existsByRole(Role.ADMIN)) {
			return MainAdminResult.ADMIN_EXISTS;
		}
		if (users.existsByEmail(normalised)) {
			return MainAdminResult.EMAIL_TAKEN;
		}
		User admin = new User();
		admin.setEmail(normalised);
		admin.setPasswordHash(passwords.encode(password));
		admin.setRole(Role.ADMIN);
		admin.setStatus(UserStatus.ENABLED);
		admin.setFirstName("Main");
		admin.setLastName("Admin");
		admin.setPreferredLanguage("fr");
		users.insert(admin);
		return MainAdminResult.CREATED;
	}

	/**
	 * Closes the account and removes what identifies the person (D-38, like wi-mall ADR-A02).
	 * Their orders, bookings, payouts and reviews stay and keep pointing to the same ids. Every
	 * open session ends at once (the token check refuses a CLOSED account). Cannot be undone.
	 *
	 * <p>Called by the admin DELETE endpoints on clients, artisans, guides and DMCs (3.2).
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
			user.setSuspendedReason(null);
			users.save(user);
			profiles.stream().filter(p -> p.role() == user.getRole()).forEach(p -> p.anonymise(user.getId()));
		});
	}
}
