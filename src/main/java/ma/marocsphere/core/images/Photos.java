package ma.marocsphere.core.images;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.core.images.PhotoResizer.Picture;
import ma.marocsphere.core.storage.ImageFile;
import ma.marocsphere.core.storage.StoredFiles;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

/**
 * Stores an uploaded photo in every size (P5.2, D-102), and removes it. For a list of images, go through
 * {@link ImageGallery}.
 */
@Component
public class Photos {

	/** How long an upload waits for its turn. */
	private static final Duration PATIENCE = Duration.ofSeconds(45);

	private final StoredFiles files;
	private final PhotoResizer resizer;
	private final Duration patience;

	/** One photo at a time: its pixels take up to about 100 MB, and the container has 768 MB for everything. */
	private final Semaphore turn = new Semaphore(1, true);

	@Autowired
	public Photos(StoredFiles files, PhotoResizer resizer) {
		this(files, resizer, PATIENCE);
	}

	/** For the tests, which do not wait 45 seconds. */
	Photos(StoredFiles files, PhotoResizer resizer, Duration patience) {
		this.files = files;
		this.resizer = resizer;
		this.patience = patience;
	}

	private record Prepared(ImageFile original, Map<PhotoSize, Picture> pictures) {
	}

	/** Stores the photo under {@code folder}: every file, or none when one of them cannot be stored. */
	public Photo store(String folder, MultipartFile upload) {
		Prepared photo = prepare(upload);
		List<String> stored = new ArrayList<>();
		try {
			String original = files.putOriginal(folder, photo.original());
			stored.add(original);
			Map<Picture, Photo.Shown> shown = new IdentityHashMap<>();
			for (Picture p : photo.pictures().values()) {
				if (!shown.containsKey(p)) {
					String key = files.putImage(folder, new ImageFile(p.webp(), ImageFile.Type.WEBP));
					stored.add(key);
					shown.put(p, new Photo.Shown(key, p.width(), p.height()));
				}
			}
			return new Photo(original, shown.get(photo.pictures().get(PhotoSize.CARD)),
					shown.get(photo.pictures().get(PhotoSize.PAGE)), shown.get(photo.pictures().get(PhotoSize.FULL)));
		}
		catch (RuntimeException ex) {
			stored.forEach(files::deleteQuietly);
			throw ex;
		}
	}

	/** Once nothing points at the photo any more. */
	public void deleteQuietly(Photo photo) {
		photo.keys().forEach(files::deleteQuietly);
	}

	public ImageView.Sizes view(Photo photo) {
		return new ImageView.Sizes(view(photo.card()), view(photo.page()), view(photo.full()));
	}

	private ImageView.Size view(Photo.Shown shown) {
		return new ImageView.Size(files.url(shown.key()), shown.width(), shown.height());
	}

	// ── Helpers ──────────────────────────────────────────────────────────────

	private Prepared prepare(MultipartFile upload) {
		if (upload == null || upload.isEmpty()) {
			throw new AppException(ErrorCode.VALIDATION_ERROR, ErrorCode.VALIDATION_ERROR.defaultMessage(),
					Map.of("fields", Map.of("file", "An image file is required (multipart field file)")));
		}
		if (upload.getSize() > ImageFile.MAX_BYTES) {
			throw new AppException(ErrorCode.UPLOAD_TOO_LARGE);
		}
		waitForTurn();
		try {
			ImageFile original = read(upload);
			return new Prepared(original, resizer.resize(original));
		}
		finally {
			turn.release();
		}
	}

	private void waitForTurn() {
		try {
			if (turn.tryAcquire(patience.toMillis(), TimeUnit.MILLISECONDS)) {
				return;
			}
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
		}
		throw new AppException(ErrorCode.UPLOAD_BUSY);
	}

	/** The bytes decide the type: a renamed text file is not an image. */
	private static ImageFile read(MultipartFile upload) {
		byte[] bytes;
		try {
			bytes = upload.getBytes();
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
		return ImageFile.sniff(bytes).map(type -> new ImageFile(bytes, type))
			.orElseThrow(() -> new AppException(ErrorCode.UPLOAD_NOT_AN_IMAGE));
	}
}
