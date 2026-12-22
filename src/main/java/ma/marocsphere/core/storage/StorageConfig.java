package ma.marocsphere.core.storage;

import java.net.URI;
import java.nio.file.Path;

import ma.marocsphere.config.StorageProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;

/** Picks the {@link FileStorage} named by {@code STORAGE_PROVIDER}. */
@Configuration
public class StorageConfig {

	@Bean
	FileStorage fileStorage(StorageProperties props) {
		return switch (props.provider()) {
			case LOCAL -> new LocalFileStorage(Path.of(props.localDir()));
			case R2 -> new R2FileStorage(r2Client(props), props.r2Bucket());
		};
	}

	/** R2 speaks S3 with region {@code auto} and path-style addressing. */
	static S3Client r2Client(StorageProperties props) {
		return S3Client.builder()
			.endpointOverride(URI.create(props.r2Endpoint()))
			.region(Region.of("auto"))
			.forcePathStyle(true)
			.httpClient(UrlConnectionHttpClient.create())
			.credentialsProvider(StaticCredentialsProvider
				.create(AwsBasicCredentials.create(props.r2AccessKeyId(), props.r2SecretAccessKey())))
			.build();
	}
}
