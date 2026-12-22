package ma.marocsphere.core.auth;

import java.time.Instant;

/**
 * Is the account behind a token still allowed in? Asked on every authenticated request, after
 * the signature, expiry, issuer and blacklist checks. Implemented by the users module, so
 * {@code core} does not depend on a module.
 *
 * <p>This is what makes suspending or closing an account, or changing its password, end its
 * sessions at once instead of when the token expires (like jovi-mall's {@code tokenVersion}).
 */
public interface TokenSubjectCheck {

	/**
	 * @param subject  the token's {@code sub}: the user id
	 * @param issuedAt the token's {@code iat} (whole seconds)
	 * @return true when the account exists, is enabled, and has not changed its password since
	 */
	boolean accepts(String subject, Instant issuedAt);
}
