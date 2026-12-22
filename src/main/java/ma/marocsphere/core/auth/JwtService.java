package ma.marocsphere.core.auth;

import java.time.Instant;
import java.util.UUID;

import ma.marocsphere.config.JwtProperties;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

/**
 * Issues access tokens. The login endpoint (Step 3.1) calls {@link #issue} after checking the
 * password. Claims: {@code sub} = user id, {@code role}, {@code jti} (unique id, used by logout),
 * {@code iss}, {@code iat}, {@code exp}.
 */
@Service
public class JwtService {

	public static final String ROLE_CLAIM = "role";

	private final JwtEncoder encoder;
	private final JwtProperties props;

	public JwtService(JwtEncoder encoder, JwtProperties props) {
		this.encoder = encoder;
		this.props = props;
	}

	public IssuedToken issue(String userId, Role role) {
		return issue(userId, role, Instant.now());
	}

	/** Same as {@link #issue(String, Role)} with an explicit issue time (used by tests). */
	public IssuedToken issue(String userId, Role role, Instant issuedAt) {
		Instant expiresAt = issuedAt.plus(props.ttl());
		String jti = UUID.randomUUID().toString();
		JwtClaimsSet claims = JwtClaimsSet.builder()
			.issuer(props.issuer())
			.subject(userId)
			.id(jti)
			.issuedAt(issuedAt)
			.expiresAt(expiresAt)
			.claim(ROLE_CLAIM, role.name())
			.build();
		JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
		String value = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
		return new IssuedToken(value, jti, expiresAt);
	}

	public record IssuedToken(String value, String jti, Instant expiresAt) {
	}
}
