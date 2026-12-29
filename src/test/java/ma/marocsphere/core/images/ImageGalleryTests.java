package ma.marocsphere.core.images;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;

import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.multipart.MultipartFile;

/**
 * What happens to the owner while a photo is prepared, which lasts seconds (P5.2). The other rules of the list are
 * tested through the routes, in {@code ProductImageTests}.
 */
class ImageGalleryTests {

	/** What the database holds; each reading is a copy, as a real one. */
	private List<GalleryImage> saved = new ArrayList<>();

	private Runnable meanwhile = () -> {
	};

	private final List<Photo> deleted = new ArrayList<>();

	private int prepared;

	private record Owner(List<GalleryImage> list) implements HasGallery {

		@Override
		public String getId() {
			return "p1";
		}

		@Override
		public List<GalleryImage> getImages() {
			return list;
		}

		@Override
		public void setImages(List<GalleryImage> images) {
			List<GalleryImage> copy = List.copyOf(images);
			list.clear();
			list.addAll(copy);
		}
	}

	private final ImageGallery gallery = new ImageGallery(new Photos(null, null) {
		@Override
		public Photo store(String folder, MultipartFile upload) {
			meanwhile.run();
			return photo(folder + "/" + ++prepared);
		}

		@Override
		public void deleteQuietly(Photo photo) {
			deleted.add(photo);
		}
	}, null);

	private final UnaryOperator<Owner> save = owner -> {
		saved = new ArrayList<>(owner.getImages());
		return owner;
	};

	private static Photo photo(String key) {
		Photo.Shown shown = new Photo.Shown(key, 10, 10);
		return new Photo("originals/" + key, shown, shown, shown);
	}

	private static GalleryImage image(String id, boolean cover) {
		return GalleryImage.of(id, cover, photo(id));
	}

	private Owner read() {
		return new Owner(new ArrayList<>(saved));
	}

	private GalleryImage add() {
		return gallery.add(this::read, o -> "products/" + o.getId(), null, false, ErrorCode.PRODUCT_IMAGE_LIMIT_REACHED, save);
	}

	@BeforeEach
	void oneImage() {
		saved.add(image("a", true));
	}

	@Test
	void whatChangedWhileAPhotoWasPreparedIsKept() {
		meanwhile = () -> saved.add(image("b", false));
		add();
		assertThat(saved).hasSize(3).extracting(GalleryImage::id).startsWith("a", "b");
		assertThat(saved).filteredOn(GalleryImage::cover).hasSize(1);
		assertThat(deleted).isEmpty();
	}

	@Test
	void theLimitIsCheckedAgainAndTheFilesAreRemoved() {
		meanwhile = () -> {
			for (int i = 1; i < ImageGallery.MAX_IMAGES; i++) {
				saved.add(image("x" + i, false));
			}
		};
		assertThatThrownBy(this::add).isInstanceOfSatisfying(AppException.class,
				ex -> assertThat(ex.code()).isEqualTo(ErrorCode.PRODUCT_IMAGE_LIMIT_REACHED));
		assertThat(saved).hasSize(ImageGallery.MAX_IMAGES);
		assertThat(deleted).containsExactly(photo("products/p1/1"));

		// Already full: no photo is prepared for nothing.
		assertThatThrownBy(this::add).isInstanceOf(AppException.class);
		assertThat(prepared).isEqualTo(1);
	}

	@Test
	void anImageDeletedWhileItsReplacementWasPreparedStaysDeleted() {
		meanwhile = () -> saved.clear();
		assertThatThrownBy(() -> gallery.replace(this::read, o -> "products/" + o.getId(), "a", null, save))
			.isInstanceOfSatisfying(AppException.class, ex -> assertThat(ex.code()).isEqualTo(ErrorCode.NOT_FOUND));
		assertThat(saved).isEmpty();
		assertThat(deleted).containsExactly(photo("products/p1/1"));
	}

	@Test
	void aReplacedPhotoIsRemovedOnlyOnceTheNewOneIsSaved() {
		gallery.replace(this::read, o -> "products/" + o.getId(), "a", null, save);
		assertThat(saved).extracting(GalleryImage::key).containsExactly("products/p1/1");
		assertThat(deleted).containsExactly(photo("a"));
	}
}
