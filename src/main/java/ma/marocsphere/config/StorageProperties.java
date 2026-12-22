package ma.marocsphere.config;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Where uploaded images go (3.3), like jovi-mall's storage providers.
 *
 * <ul>
 *   <li>{@code STORAGE_PROVIDER=local}: files in {@code STORAGE_LOCAL_DIR}, served by the API
 *       itself under {@code /api/public/files/}. For a laptop and the tests. Refused in
 *       production ({@link ProductionSafetyCheck}): a container's disk does not survive a
 *       redeploy.</li>
 *   <li>{@code STORAGE_PROVIDER=r2}: Cloudflare R2 through its S3 API, the bucket
 *       {@code R2_BUCKET}. Every {@code R2_*} variable is then required.</li>
 * </ul>
 *
 * <p>{@code STORAGE_PUBLIC_BASE_URL} is where a stored key is read from: the API builds every
 * image URL as {@code <base>/<key>} and the database keeps only keys (ADR-001 D-1), so moving
 * the images to another domain is a config change.
 */
@Validated
@ConfigurationProperties("marocsphere.storage")
public record StorageProperties(
		@NotNull(message = "STORAGE_PROVIDER must be local or r2") Provider provider,
		@NotBlank(message = "STORAGE_PUBLIC_BASE_URL must be set") String publicBaseUrl,
		String localDir,
		String r2Endpoint,
		String r2AccessKeyId,
		String r2SecretAccessKey,
		String r2Bucket) {

	public enum Provider {
		LOCAL, R2
	}

	@AssertTrue(message = "STORAGE_PROVIDER=local needs STORAGE_LOCAL_DIR")
	public boolean isLocalComplete() {
		return provider != Provider.LOCAL || !blank(localDir);
	}

	@AssertTrue(message = "STORAGE_PROVIDER=r2 needs R2_ENDPOINT, R2_ACCESS_KEY_ID, R2_SECRET_ACCESS_KEY and R2_BUCKET")
	public boolean isR2Complete() {
		return provider != Provider.R2
				|| !(blank(r2Endpoint) || blank(r2AccessKeyId) || blank(r2SecretAccessKey) || blank(r2Bucket));
	}

	@AssertTrue(message = "STORAGE_PUBLIC_BASE_URL must start with http:// or https://")
	public boolean isPublicBaseUrlHttp() {
		return publicBaseUrl == null || publicBaseUrl.startsWith("http://") || publicBaseUrl.startsWith("https://");
	}

	/** The base without a trailing slash. */
	public String base() {
		return publicBaseUrl.endsWith("/") ? publicBaseUrl.substring(0, publicBaseUrl.length() - 1) : publicBaseUrl;
	}

	private static boolean blank(String s) {
		return s == null || s.isBlank();
	}
}
