package ma.marocsphere.core.storage;

import java.util.Arrays;
import java.util.Optional;

/**
 * An uploaded image whose type was read from its first bytes, not from the name or the
 * {@code Content-Type} the browser sent (both are whatever the client says).
 */
public record ImageFile(byte[] bytes, Type type) {

	/** 10 MB, as in the legacy app. Also the multipart limit in application.yml. */
	public static final int MAX_BYTES = 10 * 1024 * 1024;

	public enum Type {
		JPEG("jpg", "image/jpeg"), PNG("png", "image/png"), WEBP("webp", "image/webp");

		private final String extension;
		private final String contentType;

		Type(String extension, String contentType) {
			this.extension = extension;
			this.contentType = contentType;
		}

		public String extension() {
			return extension;
		}

		public String contentType() {
			return contentType;
		}

		public static Optional<Type> ofExtension(String ext) {
			return Arrays.stream(values()).filter(t -> t.extension.equalsIgnoreCase(ext)).findFirst();
		}
	}

	/** The type of these bytes, if they start like a JPEG, PNG or WebP file. */
	public static Optional<Type> sniff(byte[] b) {
		if (b == null || b.length < 12) {
			return Optional.empty();
		}
		if ((b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
			return Optional.of(Type.JPEG);
		}
		if ((b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G' && b[4] == 0x0D && b[5] == 0x0A
				&& b[6] == 0x1A && b[7] == 0x0A) {
			return Optional.of(Type.PNG);
		}
		if (b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F' && b[8] == 'W' && b[9] == 'E' && b[10] == 'B'
				&& b[11] == 'P') {
			return Optional.of(Type.WEBP);
		}
		return Optional.empty();
	}
}
