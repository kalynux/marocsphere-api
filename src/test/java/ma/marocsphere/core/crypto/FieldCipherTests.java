package ma.marocsphere.core.crypto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Base64;
import java.util.List;

import ma.marocsphere.config.EncryptionProperties;
import org.junit.jupiter.api.Test;

/** Short values encrypted before they reach the database (launch plan P1.11, D-81). */
class FieldCipherTests {

	static final String KEY_A = Base64.getEncoder().encodeToString("a-key-of-32-bytes-for-the-tests!".getBytes());
	static final String KEY_B = Base64.getEncoder().encodeToString("b-key-of-32-bytes-for-the-tests!".getBytes());

	static final String VALUE = "999000000000000000000170";

	static FieldCipher cipher(String key, String... old) {
		return new FieldCipher(new EncryptionProperties(key, List.of(old)));
	}

	@Test
	void whatIsEncryptedIsReadBackAndNeverLooksTheSameTwice() {
		FieldCipher cipher = cipher(KEY_A);
		String stored = cipher.encrypt(VALUE, "ARTISAN:1");
		assertThat(stored).doesNotContain(VALUE).doesNotContain("0170");
		assertThat(cipher.decrypt(stored, "ARTISAN:1")).isEqualTo(VALUE);
		assertThat(cipher.encrypt(VALUE, "ARTISAN:1")).isNotEqualTo(stored);
	}

	@Test
	void aValueMovedToAnotherOwnerOrChangedIsRefused() {
		FieldCipher cipher = cipher(KEY_A);
		String stored = cipher.encrypt(VALUE, "ARTISAN:1");
		assertThatThrownBy(() -> cipher.decrypt(stored, "ARTISAN:2")).isInstanceOf(UnreadableValueException.class);
		char changed = stored.charAt(stored.length() - 10) == 'A' ? 'B' : 'A';
		String tampered = stored.substring(0, stored.length() - 10) + changed + stored.substring(stored.length() - 9);
		assertThatThrownBy(() -> cipher.decrypt(tampered, "ARTISAN:1")).isInstanceOf(UnreadableValueException.class);
	}

	@Test
	void whatWasNeverEncryptedIsRefusedWithoutRepeatingIt() {
		for (String value : List.of(VALUE, "", "v1.x", "v1.00000000.!!", "v1.00000000.AAAA")) {
			assertThatThrownBy(() -> cipher(KEY_A).decrypt(value, "ARTISAN:1"))
				.isInstanceOf(UnreadableValueException.class)
				.hasMessageNotContaining(VALUE);
		}
	}

	/** Changing the key: the old one still reads, the new one writes. */
	@Test
	void anOldKeyStillReadsWhatItEncrypted() {
		String stored = cipher(KEY_A).encrypt(VALUE, "ARTISAN:1");
		FieldCipher changed = cipher(KEY_B, KEY_A);
		assertThat(changed.decrypt(stored, "ARTISAN:1")).isEqualTo(VALUE);
		assertThat(changed.isCurrent(stored)).isFalse();
		assertThat(changed.isCurrent(changed.encrypt(VALUE, "ARTISAN:1"))).isTrue();
		assertThatThrownBy(() -> cipher(KEY_B).decrypt(stored, "ARTISAN:1"))
			.isInstanceOf(UnreadableValueException.class)
			.hasMessageContaining("DATA_ENCRYPTION_OLD_KEYS");
	}

	@Test
	void theKeysNeverShowInALog() {
		assertThat(new EncryptionProperties(KEY_A, List.of(KEY_B)).toString()).doesNotContain(KEY_A).doesNotContain(KEY_B);
	}
}
