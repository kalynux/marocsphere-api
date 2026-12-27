package ma.marocsphere.support;

import java.time.Instant;

import ma.marocsphere.core.auth.JwtService;
import ma.marocsphere.core.auth.Role;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.models.UserStatus;
import ma.marocsphere.modules.users.repositories.UserRepository;
import org.bson.types.ObjectId;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Real accounts for tests: since 3.1 a token is only accepted when its user exists and is
 * enabled, so a test that needs "a CLIENT" creates one.
 */
public final class TestUsers {

	public static final String PASSWORD = "correct-horse-battery";

	private TestUsers() {
	}

	/** An enabled account with {@link #PASSWORD} and a unique, confirmed email. */
	public static User create(UserRepository users, PasswordEncoder passwords, Role role) {
		User user = new User();
		user.setEmail(role.name().toLowerCase() + "-" + new ObjectId() + "@example.test");
		user.setPasswordHash(passwords.encode(PASSWORD));
		user.setEmailVerifiedAt(Instant.now());
		user.setRole(role);
		user.setStatus(UserStatus.ENABLED);
		user.setFirstName("Test");
		user.setLastName(role.name());
		user.setPreferredLanguage("en");
		return users.insert(user);
	}

	public static String bearer(JwtService jwt, User user) {
		return "Bearer " + jwt.issue(user.getId(), user.getRole()).value();
	}
}
