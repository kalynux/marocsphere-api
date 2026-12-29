package ma.marocsphere.core.images;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.core.storage.StoredFiles;
import org.bson.types.ObjectId;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

/**
 * The rules every image list follows (ADR-001): at most {@link #MAX_IMAGES}, exactly one cover
 * once there is one image, the list order is the display order.
 *
 * <p>The caller checks that the owner is the caller's, and passes how to save it. For a new photo it passes how to
 * read the owner: preparing a photo lasts seconds, so the owner is read again after it, or whatever changed in the
 * meantime would be a conflict.
 * A new photo is stored in every size ({@link Photos}) before the save, and removed again when the save fails. A
 * replaced or deleted one is removed only once the document no longer points at it.
 */
@Component
public class ImageGallery {

	public static final int MAX_IMAGES = 10;

	private final Photos photos;
	private final StoredFiles files;

	public ImageGallery(Photos photos, StoredFiles files) {
		this.photos = photos;
		this.files = files;
	}

	/** Adds one image at the end. The first image, or one sent with {@code cover=true}, is the cover. */
	public <T extends HasGallery> GalleryImage add(Supplier<T> owner, Function<T, String> folder, MultipartFile upload,
			boolean cover, ErrorCode limitReached, UnaryOperator<T> save) {
		T before = owner.get();
		requireRoom(before, limitReached);
		return storeThen(folder.apply(before), upload, photo -> {
			T now = owner.get();
			requireRoom(now, limitReached);
			List<GalleryImage> list = new ArrayList<>(now.getImages());
			boolean isCover = list.isEmpty() || cover;
			if (isCover) {
				list.replaceAll(i -> i.withCover(false));
			}
			GalleryImage added = GalleryImage.of(new ObjectId().toHexString(), isCover, photo);
			list.add(added);
			now.setImages(list);
			save.apply(now);
			return added;
		});
	}

	/** Replaces the file of one image; its id, place and cover flag stay. */
	public <T extends HasGallery> GalleryImage replace(Supplier<T> owner, Function<T, String> folder, String imageId,
			MultipartFile upload, UnaryOperator<T> save) {
		T before = owner.get();
		indexOf(before.getImages(), imageId);
		List<GalleryImage> gone = new ArrayList<>();
		GalleryImage replaced = storeThen(folder.apply(before), upload, photo -> {
			T now = owner.get();
			List<GalleryImage> list = new ArrayList<>(now.getImages());
			int index = indexOf(list, imageId);
			gone.add(list.get(index));
			list.set(index, list.get(index).withPhoto(photo));
			now.setImages(list);
			save.apply(now);
			return list.get(index);
		});
		deleteFiles(gone);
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
		deleteFiles(removed);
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
		images.forEach(this::deleteFiles);
	}

	public ImageView view(GalleryImage image) {
		return new ImageView(image.id(), files.url(image.key()), image.cover(), sizes(image));
	}

	public List<ImageView> views(List<GalleryImage> images) {
		return images.stream().map(this::view).toList();
	}

	/** The address of the cover's largest size, or {@code null} when there is no image. */
	public String coverUrl(List<GalleryImage> images) {
		return cover(images).map(i -> files.url(i.key())).orElse(null);
	}

	/** The cover in every size, or {@code null} when there is no image, or one stored before the sizes existed. */
	public ImageView.Sizes coverSizes(List<GalleryImage> images) {
		return cover(images).map(this::sizes).orElse(null);
	}

	// ── Helpers ──────────────────────────────────────────────────────────────

	private static Optional<GalleryImage> cover(List<GalleryImage> images) {
		return images.stream().filter(GalleryImage::cover).findFirst();
	}

	private ImageView.Sizes sizes(GalleryImage image) {
		return image.photo() == null ? null : photos.view(image.photo());
	}

	private void deleteFiles(GalleryImage image) {
		if (image.photo() == null) {
			files.deleteQuietly(image.key());
		}
		else {
			photos.deleteQuietly(image.photo());
		}
	}

	/** Stores the photo, then writes it in its owner; its files go again when that fails. */
	private GalleryImage storeThen(String folder, MultipartFile upload, Function<Photo, GalleryImage> write) {
		Photo photo = photos.store(folder, upload);
		try {
			return write.apply(photo);
		}
		catch (RuntimeException ex) {
			photos.deleteQuietly(photo);
			throw ex;
		}
	}

	private static void requireRoom(HasGallery owner, ErrorCode limitReached) {
		if (owner.getImages().size() >= MAX_IMAGES) {
			throw new AppException(limitReached);
		}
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
