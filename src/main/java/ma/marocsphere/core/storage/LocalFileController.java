package ma.marocsphere.core.storage;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Locale;

import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/**
 * Serves the files of {@code STORAGE_PROVIDER=local}, which is what
 * {@code STORAGE_PUBLIC_BASE_URL=http://localhost:8080/api/public/files} points at. With R2 the
 * browsers read from the bucket's domain and this answers 404.
 */
@RestController
public class LocalFileController {

	private final FileStorage storage;

	public LocalFileController(FileStorage storage) {
		this.storage = storage;
	}

	/** Whatever the case: the disk of a Windows or a Mac computer finds {@code Originals/} too. */
	private static boolean isOriginal(String key) {
		return key.toLowerCase(Locale.ROOT).startsWith(StoredFiles.ORIGINALS);
	}

	@GetMapping("/api/public/files/{*key}")
	public ResponseEntity<Resource> get(@PathVariable String key) {
		String k = key.startsWith("/") ? key.substring(1) : key;
		if (!(storage instanceof LocalFileStorage local) || isOriginal(k)) {
			throw new AppException(ErrorCode.NOT_FOUND);
		}
		Path file = local.resolve(k).filter(Files::isRegularFile)
			.orElseThrow(() -> new AppException(ErrorCode.NOT_FOUND));
		String ext = k.substring(k.lastIndexOf('.') + 1);
		MediaType type = ImageFile.Type.ofExtension(ext)
			.map(t -> MediaType.parseMediaType(t.contentType()))
			.orElse(MediaType.APPLICATION_OCTET_STREAM);
		return ResponseEntity.ok()
			.contentType(type)
			.cacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable())
			.header("X-Content-Type-Options", "nosniff")
			.body(new FileSystemResource(file));
	}
}
