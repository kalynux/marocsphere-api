package ma.marocsphere.core.images;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import ma.marocsphere.config.StorageProperties;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.core.storage.FileStorage;
import ma.marocsphere.core.storage.ImageFile;
import ma.marocsphere.core.storage.StorageException;
import ma.marocsphere.core.storage.StoredFiles;
import ma.marocsphere.support.Pictures;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

/** The files of one photo, all of them or none (P5.2). The routes are in {@code ProductImageTests}. */
class PhotosTests {

	/** Keeps the files in memory, and fails from the {@code failAt}-th one. */
	private static final class Memory implements FileStorage {

		final Map<String, byte[]> files = new TreeMap<>();

		int failAt = Integer.MAX_VALUE;

		int puts;

		@Override
		public void put(String key, byte[] bytes, String contentType) {
			if (++puts >= failAt) {
				throw new StorageException("full", null);
			}
			files.put(key, bytes);
		}

		@Override
		public void delete(String key) {
			files.remove(key);
		}
	}

	private final Memory storage = new Memory();

	private final StoredFiles stored = new StoredFiles(storage, new StorageProperties(StorageProperties.Provider.LOCAL,
			"https://images.example.com", "unused", null, null, null, null));

	private final Photos photos = new Photos(stored, new PhotoResizer());

	private Photo store(byte[] bytes) {
		return photos.store("products/p1", new MockMultipartFile("file", "a.jpg", "image/jpeg", bytes));
	}

	@Test
	void theOriginalIsKeptAsItWasSentAndItsNameIsInNoPicture() {
		byte[] sent = Pictures.phoneJpeg(2000, 1000, 1);
		Photo photo = store(sent);
		assertThat(storage.files).hasSize(4);
		assertThat(photo.original()).startsWith("originals/products/p1/").endsWith(".jpg");
		assertThat(storage.files.get(photo.original())).isEqualTo(sent);
		String name = photo.original().substring("originals/products/p1/".length()).replace(".jpg", "");
		assertThat(photos.view(photo).toString()).doesNotContain(name).doesNotContain("originals");
		assertThat(photo.card().key()).startsWith("products/p1/").endsWith(".webp");
		assertThat(photos.view(photo).card())
			.isEqualTo(new ImageView.Size("https://images.example.com/" + photo.card().key(), 480, 240));

		photos.deleteQuietly(photo);
		assertThat(storage.files).isEmpty();
	}

	@Test
	void theSizesASmallPhotoCannotFillAreOneFile() {
		Photo photo = store(Pictures.png(300, 200));
		assertThat(storage.files).hasSize(2);
		assertThat(photo.card()).isEqualTo(photo.page()).isEqualTo(photo.full()).isEqualTo(new Photo.Shown(photo.card().key(), 300, 200));
		assertThat(ImageFile.sniff(storage.files.get(photo.card().key()))).contains(ImageFile.Type.WEBP);
	}

	@Test
	void whenOneFileCannotBeStoredNoneIsLeft() {
		for (int failAt = 1; failAt <= 4; failAt++) {
			storage.puts = 0;
			storage.failAt = failAt;
			assertThatThrownBy(() -> store(Pictures.jpeg(2000, 1000))).isInstanceOf(StorageException.class);
			assertThat(storage.files).isEmpty();
		}
		// The next photo still gets its turn.
		storage.failAt = Integer.MAX_VALUE;
		assertThat(store(Pictures.png(10, 10)).full().width()).isEqualTo(10);
	}

	@Test
	void aPhotoWhoseTurnDoesNotComeIsRefusedAndTheNextOneIsTaken() throws Exception {
		CountDownLatch started = new CountDownLatch(1);
		CountDownLatch finish = new CountDownLatch(1);
		Photos busy = new Photos(stored, new PhotoResizer() {
			@Override
			public Map<PhotoSize, Picture> resize(ImageFile photo) {
				started.countDown();
				try {
					assertThat(finish.await(20, TimeUnit.SECONDS)).isTrue();
				}
				catch (InterruptedException ex) {
					throw new IllegalStateException(ex);
				}
				return super.resize(photo);
			}
		}, Duration.ofMillis(50));
		MockMultipartFile photo = new MockMultipartFile("file", "a.png", "image/png", Pictures.png(10, 10));

		CompletableFuture<Photo> first = CompletableFuture.supplyAsync(() -> busy.store("products/p1", photo));
		assertThat(started.await(20, TimeUnit.SECONDS)).isTrue();
		assertThatThrownBy(() -> busy.store("products/p1", photo)).isInstanceOfSatisfying(AppException.class,
				ex -> assertThat(ex.code()).isEqualTo(ErrorCode.UPLOAD_BUSY));
		finish.countDown();
		assertThat(first.get(20, TimeUnit.SECONDS).card().width()).isEqualTo(10);
		assertThat(busy.store("products/p1", photo).card().width()).isEqualTo(10);
	}
}
