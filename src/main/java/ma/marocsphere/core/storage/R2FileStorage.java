package ma.marocsphere.core.storage;

import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

/**
 * {@code STORAGE_PROVIDER=r2}: Cloudflare R2 through its S3 API. The API is the only writer;
 * browsers read the files from {@code STORAGE_PUBLIC_BASE_URL} (the bucket's public domain).
 */
public class R2FileStorage implements FileStorage {

	/** Keys never change content (a replaced image gets a new key), so readers may cache for long. */
	static final String CACHE_CONTROL = "public, max-age=31536000, immutable";

	private final S3Client s3;
	private final String bucket;

	public R2FileStorage(S3Client s3, String bucket) {
		this.s3 = s3;
		this.bucket = bucket;
	}

	@Override
	public void put(String key, byte[] bytes, String contentType) {
		try {
			s3.putObject(PutObjectRequest.builder()
				.bucket(bucket)
				.key(key)
				.contentType(contentType)
				.cacheControl(CACHE_CONTROL)
				.build(), RequestBody.fromBytes(bytes));
		}
		catch (SdkException ex) {
			throw new StorageException("Could not store " + key + " in R2", ex);
		}
	}

	@Override
	public void delete(String key) {
		try {
			s3.deleteObject(DeleteObjectRequest.builder().bucket(bucket).key(key).build());
		}
		catch (SdkException ex) {
			throw new StorageException("Could not delete " + key + " from R2", ex);
		}
	}
}
