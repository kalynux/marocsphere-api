package ma.marocsphere.core.auth;

import java.nio.charset.StandardCharsets;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Passwords are stored as BCrypt hashes (cost 10, Spring's default), as in the legacy app. */
@Configuration(proxyBeanMethods = false)
public class PasswordConfig {

	/** BCrypt reads at most 72 bytes; a longer password is refused rather than silently cut. */
	public static final int MAX_BYTES = 72;

	@Bean
	PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}

	public static boolean fitsBcrypt(String password) {
		return password != null && password.getBytes(StandardCharsets.UTF_8).length <= MAX_BYTES;
	}
}
