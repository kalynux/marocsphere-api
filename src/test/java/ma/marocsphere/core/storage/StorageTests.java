package ma.marocsphere.core.storage;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import ma.marocsphere.config.StorageProperties;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;

/** The two stores, and reading an image's type from its bytes. */
@Testcontainers
class StorageTests {

	/**
	 * An S3-compatible server standing in for R2 (it accepts any credentials). It is ready once it
	 * answers a request (listing the buckets): the default wait stops as soon as the port listens,
	 * while the server is still starting. On a busy machine the first call then passed the client's
	 * 30-second timeout, the client sent it again, and the bucket the first one had made was refused
	 * as already there.
	 */
	@Container
	static final GenericContainer<?> S3 = new GenericContainer<>("adobe/s3mock:5.2.3").withExposedPorts(9090)
		.waitingFor(Wait.forHttp("/").forPort(9090).forStatusCode(200).withStartupTimeout(Duration.ofMinutes(3)));

	static final byte[] PNG = { (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0x0D };

	@TempDir
	Path dir;

	@Test
	void imageTypeComesFromTheBytes() {
		assertThat(ImageFile.sniff(PNG)).contains(ImageFile.Type.PNG);
		assertThat(ImageFile.sniff(new byte[] { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0, 0, 0, 0, 0, 0, 0, 0, 0 }))
			.contains(ImageFile.Type.JPEG);
		assertThat(ImageFile.sniff("RIFF\0\0\0\0WEBPVP8 ".getBytes())).contains(ImageFile.Type.WEBP);
		assertThat(ImageFile.sniff("<svg xmlns='x'/>....".getBytes())).isEmpty();
		assertThat(ImageFile.sniff("GIF89a......".getBytes())).isEmpty();
		assertThat(ImageFile.sniff(new byte[3])).isEmpty();
	}

	@Test
	void localStorageWritesReplacesAndDeletes() throws Exception {
		LocalFileStorage store = new LocalFileStorage(dir);
		store.put("products/p1/a.png", PNG, "image/png");
		assertThat(Files.readAllBytes(dir.resolve("products/p1/a.png"))).isEqualTo(PNG);
		store.put("products/p1/a.png", new byte[] { 1 }, "image/png");
		assertThat(Files.readAllBytes(dir.resolve("products/p1/a.png"))).containsExactly(1);
		store.delete("products/p1/a.png");
		store.delete("products/p1/a.png");
		assertThat(dir.resolve("products/p1/a.png")).doesNotExist();
	}

	@Test
	void localStorageNeverLeavesItsFolder() {
		LocalFileStorage store = new LocalFileStorage(dir.resolve("root"));
		assertThat(store.resolve("../outside.png")).isEmpty();
		assertThat(store.resolve("products/../../outside.png")).isEmpty();
		assertThat(store.resolve("/etc/passwd")).isEmpty();
		assertThat(store.resolve("products\\..\\x")).isEmpty();
		assertThat(store.resolve("")).isEmpty();
		assertThat(store.resolve("products/p1/a.png")).isPresent();
	}

	@Test
	void r2StorageTalksS3() {
		StorageProperties props = new StorageProperties(StorageProperties.Provider.R2, "https://images.example.test", null,
				"http://" + S3.getHost() + ":" + S3.getMappedPort(9090), "test-key", "test-secret", "images");
		S3Client s3 = StorageConfig.r2Client(props);
		s3.createBucket(b -> b.bucket("images"));
		R2FileStorage store = new R2FileStorage(s3, "images");

		store.put("products/p1/a.png", PNG, "image/png");
		ResponseBytes<GetObjectResponse> read = s3.getObjectAsBytes(b -> b.bucket("images").key("products/p1/a.png"));
		assertThat(read.asByteArray()).isEqualTo(PNG);
		assertThat(read.response().contentType()).isEqualTo("image/png");
		assertThat(read.response().cacheControl()).isEqualTo(R2FileStorage.CACHE_CONTROL);

		store.delete("products/p1/a.png");
		store.delete("products/p1/a.png");
		org.assertj.core.api.Assertions
			.assertThatThrownBy(() -> s3.getObjectAsBytes(b -> b.bucket("images").key("products/p1/a.png")))
			.isInstanceOf(NoSuchKeyException.class);
	}

	@Test
	void anUnreachableStoreIsAStorageException() {
		StorageProperties props = new StorageProperties(StorageProperties.Provider.R2, "https://images.example.test", null,
				"http://127.0.0.1:1", "key", "secret", "images");
		R2FileStorage store = new R2FileStorage(StorageConfig.r2Client(props), "images");
		org.assertj.core.api.Assertions.assertThatThrownBy(() -> store.put("k.png", PNG, "image/png"))
			.isInstanceOf(StorageException.class);
	}
}
