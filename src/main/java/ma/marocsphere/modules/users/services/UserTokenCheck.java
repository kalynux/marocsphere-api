package ma.marocsphere.modules.users.services;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import ma.marocsphere.core.auth.TokenSubjectCheck;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.repositories.UserRepository;
import org.bson.types.ObjectId;
import org.springframework.stereotype.Component;

/**
 * A token is refused once its account is suspended, closed or gone, or when the password was
 * changed after the token was issued. One read of {@code users} by id per request.
 */
@Component
public class UserTokenCheck implements TokenSubjectCheck {

	private final UserRepository users;

	public UserTokenCheck(UserRepository users) {
		this.users = users;
	}

	@Override
	public boolean accepts(String subject, Instant issuedAt) {
		if (subject == null || !ObjectId.isValid(subject)) {
			return false;
		}
		User user = users.findById(subject).orElse(null);
		if (user == null || !user.isEnabled()) {
			return false;
		}
		Instant changed = user.getPasswordChangedAt();
		// `iat` has whole seconds: compare at that precision, or a token issued in the same second
		// as the change (e.g. right after it) would be refused.
		return changed == null || issuedAt == null || !issuedAt.isBefore(changed.truncatedTo(ChronoUnit.SECONDS));
	}
}
