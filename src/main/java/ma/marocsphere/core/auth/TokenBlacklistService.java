package ma.marocsphere.core.auth;

import java.time.Instant;

import org.springframework.stereotype.Service;

/**
 * Revokes tokens (logout) and answers whether a token was revoked. Every authenticated request
 * asks {@link #isRevoked}, through the JWT validator in {@link JwtConfig}.
 */
@Service
public class TokenBlacklistService {

	private final RevokedTokenRepository tokens;

	public TokenBlacklistService(RevokedTokenRepository tokens) {
		this.tokens = tokens;
	}

	public void revoke(String jti, Instant expiresAt) {
		tokens.save(new RevokedToken(jti, expiresAt));
	}

	public boolean isRevoked(String jti) {
		return jti != null && tokens.existsById(jti);
	}
}
