package ma.marocsphere.modules.auth.dto;

import java.time.Instant;

import ma.marocsphere.modules.users.dto.AccountResponse;

/**
 * What login and sign-up return. The token itself is only in the httpOnly cookie, never in the
 * body, so page scripts cannot read it (D-40). {@code expiresAt} tells the frontend when to ask
 * the user to sign in again.
 */
public record SessionResponse(AccountResponse user, Instant expiresAt) {
}
