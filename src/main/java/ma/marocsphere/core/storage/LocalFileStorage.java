package ma.marocsphere.core.storage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Optional;

/**
 * {@code STORAGE_PROVIDER=local}: files under {@code STORAGE_LOCAL_DIR}, served back by
 * {@code LocalFileController}. Development and tests only.
 */
public class LocalFileStorage implements FileStorage {

	private final Path root;

	public LocalFileStorage(Path root) {
		this.root = root.toAbsolutePath().normalize();
	}

	@Override
	public void put(String key, byte[] bytes, String contentType) {
		Path target = resolve(key).orElseThrow(() -> new IllegalArgumentException("Invalid storage key: " + key));
		try {
			Files.createDirectories(target.getParent());
			Path tmp = Files.createTempFile(target.getParent(), ".upload-", ".tmp");
			Files.write(tmp, bytes);
			Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		}
		catch (IOException ex) {
			throw new StorageException("Could not write " + key, ex);
		}
	}

	@Override
	public void delete(String key) {
		Optional<Path> target = resolve(key);
		if (target.isEmpty()) {
			return;
		}
		try {
			Files.deleteIfExists(target.get());
		}
		catch (IOException ex) {
			throw new StorageException("Could not delete " + key, ex);
		}
	}

	/** The file of a key, if the key stays inside the root ({@code ../} and absolute paths do not). */
	public Optional<Path> resolve(String key) {
		if (key == null || key.isBlank() || key.contains("\\") || key.startsWith("/")) {
			return Optional.empty();
		}
		Path path = root.resolve(key).normalize();
		return path.startsWith(root) && !path.equals(root) ? Optional.of(path) : Optional.empty();
	}
}
