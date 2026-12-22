package ma.marocsphere.core.images;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.core.storage.ImageFile;
import ma.marocsphere.core.storage.StoredFiles;
import org.bson.types.ObjectId;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

/**
 * The rules every image list follows (ADR-001): at most {@link #MAX_IMAGES}, exactly one cover
 * once there is one image, the list order is the display order.
 *
 * <p>The caller has already checked that the owner is the caller's, and passes how to save it.
 * A new file is stored before the save and removed again when the save fails. A replaced or
 * deleted file is removed only once the document no longer points at it.
 */
@Component
public class ImageGallery {

	public static final int MAX_IMAGES = 10;

	private final StoredFiles files;

	public ImageGallery(StoredFiles files) {
		this.files = files;
	}

	/** Adds one image at the end. The first image, or one sent with {@code cover=true}, is the cover. */
	public <T extends HasGallery> GalleryImage add(T owner, String folder, MultipartFile upload, boolean cover,
			ErrorCode limitReached, UnaryOperator<T> save) {
		if (owner.getImages().size() >= MAX_IMAGES) {
			throw new AppException(limitReached);
		}
		ImageFile image = read(upload);
		String key = files.putImage(folder, image);
		List<GalleryImage> list = new ArrayList<>(owner.getImages());
		boolean isCover = list.isEmpty() || cover;
		if (isCover) {
			list.replaceAll(i -> i.withCover(false));
		}
		GalleryImage added = new GalleryImage(new ObjectId().toHexString(), key, isCover);
		list.add(added);
		saveOrUndo(owner, list, key, save);
		return added;
	}

	/** Replaces the file of one image; its id, place and cover flag stay. */
	public <T extends HasGallery> GalleryImage replace(T owner, String folder, String imageId, MultipartFile upload,
			UnaryOperator<T> save) {
		List<GalleryImage> list = new ArrayList<>(owner.getImages());
		int index = indexOf(list, imageId);
		ImageFile image = read(upload);
		String key = files.putImage(folder, image);
		String old = list.get(index).key();
		GalleryImage replaced = list.get(index).withKey(key);
		list.set(index, replaced);
		saveOrUndo(owner, list, key, save);
		files.deleteQuietly(old);
		return replaced;
	}

	/** Removing the cover makes the first remaining image the cover. */
	public <T extends HasGallery> void delete(T owner, String imageId, UnaryOperator<T> save) {
		List<GalleryImage> list = new ArrayList<>(owner.getImages());
		GalleryImage removed = list.remove(indexOf(list, imageId));
		if (removed.cover() && !list.isEmpty()) {
			list.set(0, list.get(0).withCover(true));
		}
		owner.setImages(list);
		save.apply(owner);
		files.deleteQuietly(removed.key());
	}

	public <T extends HasGallery> List<GalleryImage> setCover(T owner, String imageId, UnaryOperator<T> save) {
		List<GalleryImage> list = new ArrayList<>(owner.getImages());
		indexOf(list, imageId);
		list.replaceAll(i -> i.withCover(i.id().equals(imageId)));
		owner.setImages(list);
		return save.apply(owner).getImages();
	}

	/** {@code imageIds} must name every image exactly once. */
	public <T extends HasGallery> List<GalleryImage> reorder(T owner, List<String> imageIds, UnaryOperator<T> save) {
		List<GalleryImage> current = owner.getImages();
		if (imageIds.size() != current.size() || new HashSet<>(imageIds).size() != imageIds.size()) {
			throw invalidOrder();
		}
		List<GalleryImage> ordered = new ArrayList<>();
		for (String id : imageIds) {
			ordered.add(current.stream().filter(i -> i.id().equals(id)).findFirst().orElseThrow(ImageGallery::invalidOrder));
		}
		owner.setImages(ordered);
		return save.apply(owner).getImages();
	}

	/** After the owner is deleted: its files are no longer reachable. */
	public void deleteFiles(List<GalleryImage> images) {
		images.forEach(i -> files.deleteQuietly(i.key()));
	}

	public ImageView view(GalleryImage image) {
		return new ImageView(image.id(), files.url(image.key()), image.cover());
	}

	public List<ImageView> views(List<GalleryImage> images) {
		return images.stream().map(this::view).toList();
	}

	/** The cover's URL, or {@code null} when there is no image. */
	public String coverUrl(List<GalleryImage> images) {
		return images.stream().filter(GalleryImage::cover).findFirst().map(i -> files.url(i.key())).orElse(null);
	}

	// ── Helpers ──────────────────────────────────────────────────────────────

	private <T extends HasGallery> void saveOrUndo(T owner, List<GalleryImage> list, String newKey,
			UnaryOperator<T> save) {
		owner.setImages(list);
		try {
			save.apply(owner);
		}
		catch (RuntimeException ex) {
			files.deleteQuietly(newKey);
			throw ex;
		}
	}

	/** The bytes decide the type: a renamed text file is not an image. */
	static ImageFile read(MultipartFile upload) {
		if (upload == null || upload.isEmpty()) {
			throw new AppException(ErrorCode.VALIDATION_ERROR, ErrorCode.VALIDATION_ERROR.defaultMessage(),
					Map.of("fields", Map.of("file", "An image file is required (multipart field file)")));
		}
		if (upload.getSize() > ImageFile.MAX_BYTES) {
			throw new AppException(ErrorCode.UPLOAD_TOO_LARGE);
		}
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

	private static int indexOf(List<GalleryImage> list, String imageId) {
		for (int i = 0; i < list.size(); i++) {
			if (list.get(i).id().equals(imageId)) {
				return i;
			}
		}
		throw new AppException(ErrorCode.NOT_FOUND, "Image not found");
	}

	private static AppException invalidOrder() {
		return new AppException(ErrorCode.VALIDATION_ERROR, ErrorCode.VALIDATION_ERROR.defaultMessage(),
				Map.of("fields", Map.of("imageIds", "List every image id exactly once")));
	}
}
