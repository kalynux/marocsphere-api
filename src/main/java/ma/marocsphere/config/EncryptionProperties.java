package ma.marocsphere.config;

import java.util.Base64;
import java.util.List;
import java.util.stream.Stream;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * The key that encrypts personal values before they reach the database (launch plan P1.11, D-81):
 * today, the RIB artisans and guides are paid on.
 *
 * <ul>
 *   <li>{@code DATA_ENCRYPTION_KEY}: 32 random bytes in base64 ({@code openssl rand -base64 32}). Required
 *       everywhere. Lost, what it encrypted cannot be read again: a copy is kept away from the server.</li>
 *   <li>{@code DATA_ENCRYPTION_OLD_KEYS}: the keys before it, separated by commas, only while the key is
 *       being changed (deploy/README.md, "Changing the encryption key").</li>
 * </ul>
 */
@Validated
@ConfigurationProperties("marocsphere.encryption")
public record EncryptionProperties(@NotBlank(message = "DATA_ENCRYPTION_KEY must be set") String key,
		List<String> oldKeys) {

	private static final int KEY_BYTES = 32;

	public EncryptionProperties {
		key = key == null ? null : key.strip();
		oldKeys = oldKeys == null ? List.of() : oldKeys.stream().map(String::strip).filter(k -> !k.isEmpty()).toList();
	}

	@AssertTrue(message = "DATA_ENCRYPTION_KEY must be 32 random bytes in base64 (openssl rand -base64 32)")
	public boolean isKeyValid() {
		return key == null || key.isEmpty() || isKey(key);
	}

	@AssertTrue(message = "DATA_ENCRYPTION_OLD_KEYS holds earlier values of DATA_ENCRYPTION_KEY, separated by commas")
	public boolean isOldKeysValid() {
		return oldKeys.stream().allMatch(EncryptionProperties::isKey);
	}

	/** The current key first, then the old ones. */
	public List<byte[]> keyBytes() {
		return Stream.concat(Stream.of(key), oldKeys.stream()).map(Base64.getDecoder()::decode).toList();
	}

	private static boolean isKey(String value) {
		try {
			return Base64.getDecoder().decode(value).length == KEY_BYTES;
		}
		catch (IllegalArgumentException ex) {
			return false;
		}
	}

	/** Never the keys. */
	@Override
	public String toString() {
		return "EncryptionProperties[key=***, oldKeys=" + oldKeys.size() + "]";
	}
}
