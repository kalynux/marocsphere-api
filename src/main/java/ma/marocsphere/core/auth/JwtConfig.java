package ma.marocsphere.core.auth;

import java.nio.charset.StandardCharsets;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import ma.marocsphere.config.JwtProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/**
 * Signs and verifies our own JWTs with one shared secret (HS256, {@code JWT_SECRET}).
 *
 * <p>A token is accepted only if: the signature is valid, it is not expired, its issuer is
 * {@code JWT_ISSUER}, and its {@code jti} is not in the blacklist (logged out).
 */
@Configuration(proxyBeanMethods = false)
public class JwtConfig {

	/** Part of the validator's message; the 401 handler looks for it to answer AUTH_TOKEN_REVOKED. */
	public static final String REVOKED_DESCRIPTION = "Token has been revoked";

	@Bean
	SecretKey jwtSigningKey(JwtProperties props) {
		return new SecretKeySpec(props.secret().getBytes(StandardCharsets.UTF_8), "HmacSHA256");
	}

	@Bean
	JwtEncoder jwtEncoder(SecretKey jwtSigningKey) {
		return new NimbusJwtEncoder(new ImmutableSecret<>(jwtSigningKey));
	}

	@Bean
	JwtDecoder jwtDecoder(SecretKey jwtSigningKey, JwtProperties props, TokenBlacklistService blacklist) {
		NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(jwtSigningKey).macAlgorithm(MacAlgorithm.HS256).build();
		OAuth2TokenValidator<Jwt> notRevoked = jwt -> blacklist.isRevoked(jwt.getId())
				? OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", REVOKED_DESCRIPTION, null))
				: OAuth2TokenValidatorResult.success();
		decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
				JwtValidators.createDefaultWithIssuer(props.issuer()), notRevoked));
		return decoder;
	}
}
