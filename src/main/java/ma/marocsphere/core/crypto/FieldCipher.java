package ma.marocsphere.core.crypto;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import ma.marocsphere.config.EncryptionProperties;
import org.springframework.stereotype.Component;

/**
 * Encrypts short personal values before they reach the database (launch plan P1.11, D-81), with
 * AES-256-GCM: a stolen copy of the database does not reveal them, and a changed value is refused.
 *
 * <p>Stored as {@code v1.<key id>.<nonce and encrypted text>}. The key id (the start of the key's
 * fingerprint) says which key reads it, so an old key can stay readable while the key is changed.
 *
 * <p>{@code owner}: whose value it is. It is not stored in it, but the value reads back only with the same
 * one, so copying an encrypted value onto someone else's document gives nothing.
 */
@Component
public class FieldCipher {

	private static final String VERSION = "v1";
	private static final int NONCE_BYTES = 12;
	private static final int TAG_BITS = 128;
	private static final SecureRandom RANDOM = new SecureRandom();

	private final String currentId;
	private final Map<String, SecretKey> keys = new LinkedHashMap<>();

	public FieldCipher(EncryptionProperties settings) {
		for (byte[] key : settings.keyBytes()) {
			keys.putIfAbsent(id(key), new SecretKeySpec(key, "AES"));
		}
		this.currentId = keys.keySet().iterator().next();
	}

	public String encrypt(String text, String owner) {
		byte[] nonce = new byte[NONCE_BYTES];
		RANDOM.nextBytes(nonce);
		try {
			byte[] encrypted = cipher(Cipher.ENCRYPT_MODE, keys.get(currentId), nonce, owner)
				.doFinal(text.getBytes(StandardCharsets.UTF_8));
			byte[] stored = ByteBuffer.allocate(nonce.length + encrypted.length).put(nonce).put(encrypted).array();
			return VERSION + "." + currentId + "." + Base64.getEncoder().encodeToString(stored);
		}
		catch (GeneralSecurityException ex) {
			throw new IllegalStateException("Cannot encrypt", ex);
		}
	}

	/** Throws {@link UnreadableValueException}, whose message never repeats the value. */
	public String decrypt(String stored, String owner) {
		String[] parts = stored.split("\\.", -1);
		if (parts.length != 3 || !parts[0].equals(VERSION)) {
			throw new UnreadableValueException("not an encrypted value");
		}
		SecretKey key = keys.get(parts[1]);
		if (key == null) {
			throw new UnreadableValueException("no key " + parts[1]
					+ ": it is neither DATA_ENCRYPTION_KEY nor one of DATA_ENCRYPTION_OLD_KEYS");
		}
		try {
			byte[] bytes = Base64.getDecoder().decode(parts[2]);
			if (bytes.length <= NONCE_BYTES) {
				throw new UnreadableValueException("the encrypted value is cut short");
			}
			byte[] nonce = Arrays.copyOf(bytes, NONCE_BYTES);
			byte[] text = cipher(Cipher.DECRYPT_MODE, key, nonce, owner)
				.doFinal(bytes, NONCE_BYTES, bytes.length - NONCE_BYTES);
			return new String(text, StandardCharsets.UTF_8);
		}
		catch (GeneralSecurityException | IllegalArgumentException ex) {
			throw new UnreadableValueException("the encrypted value was changed, or belongs to someone else");
		}
	}

	/** Whether the current key made it (otherwise it is to be encrypted again). */
	public boolean isCurrent(String stored) {
		return stored.startsWith(VERSION + "." + currentId + ".");
	}

	private static Cipher cipher(int mode, SecretKey key, byte[] nonce, String owner) throws GeneralSecurityException {
		Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
		cipher.init(mode, key, new GCMParameterSpec(TAG_BITS, nonce));
		cipher.updateAAD(owner.getBytes(StandardCharsets.UTF_8));
		return cipher;
	}

	private static String id(byte[] key) {
		try {
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(key), 0, 4);
		}
		catch (GeneralSecurityException ex) {
			throw new IllegalStateException(ex);
		}
	}
}
