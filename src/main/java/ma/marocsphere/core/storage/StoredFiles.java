package ma.marocsphere.core.storage;

import java.util.UUID;

import ma.marocsphere.config.StorageProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * What the modules use: store an image under a fresh key, remove one, and turn a key into the
 * URL a browser reads it from.
 */
@Component
public class StoredFiles {

	private static final Logger log = LoggerFactory.getLogger(StoredFiles.class);

	private final FileStorage storage;
	private final StorageProperties props;

	public StoredFiles(FileStorage storage, StorageProperties props) {
		this.storage = storage;
		this.props = props;
	}

	/** Stores a checked image under {@code <folder>/<uuid>.<ext>} and returns the key. */
	public String putImage(String folder, ImageFile image) {
		String key = folder + "/" + UUID.randomUUID() + "." + image.type().extension();
		storage.put(key, image.bytes(), image.type().contentType());
		return key;
	}

	/**
	 * Removes a file after the database no longer points at it. A failure only leaves an
	 * unreachable file behind, so it is logged, never thrown back at the user.
	 */
	public void deleteQuietly(String key) {
		if (key == null) {
			return;
		}
		try {
			storage.delete(key);
		}
		catch (RuntimeException ex) {
			log.warn("Could not delete stored file {}: {}", key, ex.toString());
		}
	}

	public String url(String key) {
		return key == null ? null : props.base() + "/" + key;
	}
}
