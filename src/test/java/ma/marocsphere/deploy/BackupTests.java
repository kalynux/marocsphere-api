package ma.marocsphere.deploy;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.IndexOptions;
import com.mongodb.client.model.Indexes;
import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.jobs.Job;
import org.bson.Document;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.ExecConfig;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.images.builder.ImageFromDockerfile;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mongodb.MongoDBContainer;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.S3Object;

/**
 * The image that makes the backups (deploy/backup), run as on the server against a real MongoDB and a stand-in
 * for the bucket (P1.12, D-87).
 */
@Testcontainers
class BackupTests {

	private static final String DATABASE = "marocsphere";
	private static final String EMAIL = "amina.tazi@example.com";

	private static final Network NETWORK = Network.newNetwork();

	private static final ImageFromDockerfile IMAGE = new ImageFromDockerfile("marocsphere-backup-test", false)
		.withFileFromPath(".", Path.of("deploy", "backup"));

	@Container
	private static final MongoDBContainer SOURCE = mongo("source");

	@Container
	private static final MongoDBContainer EMPTY = mongo("empty");

	@Container
	private static final GenericContainer<?> S3 = new GenericContainer<>("adobe/s3mock:5.2.3").withExposedPorts(9090)
		.withNetwork(NETWORK)
		.withNetworkAliases("bucket")
		.withEnv("COM_ADOBE_TESTING_S3MOCK_STORE_INITIAL_BUCKETS", "backups")
		.waitingFor(Wait.forHttp("/").forPort(9090).forStatusCode(200).withStartupTimeout(Duration.ofMinutes(3)));

	@Container
	private static final GenericContainer<?> BACKUP = new GenericContainer<>(IMAGE).withNetwork(NETWORK)
		.withCreateContainerCmdModifier(create -> create.withEntrypoint("sleep", "infinity").withCmd());

	private static String publicKey;
	private static String privateKey;
	private static MongoClient source;
	private static MongoClient empty;
	private static S3Client s3;

	private static MongoDBContainer mongo(String name) {
		return new MongoDBContainer("mongo:8.0").withReplicaSet()
			.withNetwork(NETWORK)
			.withNetworkAliases(name)
			.withTmpFs(Map.of("/data/db", "rw"));
	}

	private record Run(long exitCode, String output) {
	}

	/** One command of the image, to its end, in a container that only waits. */
	private static Run backup(String database, Map<String, String> settings, String... command) {
		Map<String, String> env = new HashMap<>(Map.of("MONGO_URI", "mongodb://" + database + ":27017/?directConnection=true",
				"BACKUP_PUBLIC_KEY", String.valueOf(publicKey), "BACKUP_R2_ENDPOINT", "http://bucket:9090",
				"BACKUP_R2_BUCKET", "backups", "BACKUP_R2_ACCESS_KEY_ID", "test", "BACKUP_R2_SECRET_ACCESS_KEY", "test"));
		env.putAll(settings);
		String[] line = Stream.concat(Stream.of("backup"), Stream.of(command)).toArray(String[]::new);
		try {
			org.testcontainers.containers.Container.ExecResult ended = BACKUP
				.execInContainer(ExecConfig.builder().envVars(env).command(line).build());
			return new Run(ended.getExitCode(), ended.getStdout() + ended.getStderr());
		}
		catch (IOException | InterruptedException ex) {
			throw new IllegalStateException(ex);
		}
	}

	private static String line(String text, String start) {
		return text.lines().filter(l -> l.contains(start)).map(l -> l.substring(l.indexOf(start)).strip()).findFirst().orElseThrow();
	}

	@BeforeAll
	static void keysAndClients() {
		String keys = backup("source", Map.of(), "new-key").output();
		publicKey = line(keys, "age1");
		privateKey = line(keys, "AGE-SECRET-KEY-");
		source = MongoClients.create(SOURCE.getReplicaSetUrl());
		empty = MongoClients.create(EMPTY.getReplicaSetUrl());
		s3 = S3Client.builder()
			.endpointOverride(URI.create("http://" + S3.getHost() + ":" + S3.getMappedPort(9090)))
			.region(Region.of("auto"))
			.forcePathStyle(true)
			.credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create("test", "test")))
			.build();
	}

	@AfterAll
	static void close() {
		source.close();
		empty.close();
		s3.close();
	}

	@BeforeEach
	void aDatabaseAndAnEmptyBucket() {
		stored("").forEach(o -> s3.deleteObject(b -> b.bucket("backups").key(o.key())));
		empty.getDatabase(DATABASE).drop();
		MongoDatabase db = source.getDatabase(DATABASE);
		db.drop();
		db.getCollection("users").createIndex(Indexes.ascending("email"), new IndexOptions().unique(true));
		db.getCollection("users").insertOne(new Document("email", EMAIL));
		db.getCollection("orders")
			.insertMany(IntStream.range(0, 3000).mapToObj(i -> new Document("reference", "OR-" + i).append("total", 100L + i)).toList());
	}

	/** A restore wants the exact name. */
	private static String newest() {
		return stored("daily/").getLast().key();
	}

	private static List<S3Object> stored(String prefix) {
		return s3.listObjectsV2(b -> b.bucket("backups").prefix(prefix)).contents();
	}

	private static Document lastRun() {
		return source.getDatabase(DATABASE).getCollection(Collections.JOB_RUNS).find(new Document("_id", Job.DATABASE_BACKUP.lock())).first();
	}

	/** MongoDB's own checksum of each collection; the record of the backup itself changes after the copy. */
	private static Document checksums(MongoClient client) {
		Document sums = client.getDatabase(DATABASE).runCommand(new Document("dbHash", 1)).get("collections", Document.class);
		sums.remove(Collections.JOB_RUNS);
		return sums;
	}

	@Test
	void whatIsRestoredIsWhatWasSaved() {
		Run made = backup("source", Map.of(), "now");
		assertThat(made.exitCode()).as(made.output()).isZero();
		assertThat(lastRun().getDate("lastSuccessAt")).isAfterOrEqualTo(lastRun().getDate("lastStartedAt"));
		assertThat(lastRun()).containsKey("watchedSince").doesNotContainKey("lastFailureAt");

		Run restored = backup("empty", Map.of("BACKUP_PRIVATE_KEY", privateKey), "restore", newest());
		assertThat(restored.exitCode()).as(restored.output()).isZero();
		assertThat(checksums(empty)).isEqualTo(checksums(source)).containsKeys("users", "orders");
		assertThat(empty.getDatabase(DATABASE).getCollection("users").listIndexes()).extracting(i -> i.getString("name"))
			.contains("email_1");
	}

	@Test
	void theStoredCopyIsUnreadableAndOneADayIsKeptForTheMonth() {
		assertThat(backup("source", Map.of(), "now").exitCode()).isZero();
		assertThat(backup("source", Map.of(), "now").exitCode()).isZero();
		assertThat(stored("daily/")).hasSize(2);
		assertThat(stored("monthly/")).hasSize(1);

		byte[] copy = s3.getObjectAsBytes(b -> b.bucket("backups").key(stored("monthly/").getFirst().key())).asByteArray();
		assertThat(new String(copy, StandardCharsets.ISO_8859_1)).startsWith("age-encryption.org/v1").doesNotContain(EMAIL);
		assertThat(backup("source", Map.of(), "list").output().lines().filter(l -> l.contains(".archive.gz.age"))).hasSize(3);
	}

	@Test
	void anotherKeyOpensNothingAndDeletesNothing() {
		assertThat(backup("source", Map.of(), "now").exitCode()).isZero();
		empty.getDatabase(DATABASE).getCollection("users").insertOne(new Document("email", "kept@example.com"));
		String other = line(backup("empty", Map.of(), "new-key").output(), "AGE-SECRET-KEY-");
		Run refused = backup("empty", Map.of("BACKUP_PRIVATE_KEY", other), "restore", "--replace", newest());
		assertThat(refused.exitCode()).isNotZero();
		assertThat(refused.output()).contains("nothing was changed");
		assertThat(empty.getDatabase(DATABASE).getCollection("users").countDocuments()).isEqualTo(1);

		assertThat(backup("empty", Map.of("BACKUP_PRIVATE_KEY", other), "check", "latest").exitCode()).isNotZero();
		Run checked = backup("empty", Map.of("BACKUP_PRIVATE_KEY", privateKey), "check", "latest");
		assertThat(checked.exitCode()).as(checked.output()).isZero();
		assertThat(empty.getDatabase(DATABASE).getCollection("users").countDocuments()).isEqualTo(1);
	}

	@Test
	void aDatabaseWithDataIsOnlyReplacedWhenAsked() {
		assertThat(backup("source", Map.of(), "now").exitCode()).isZero();
		empty.getDatabase(DATABASE).getCollection("leftovers").insertOne(new Document("old", true));
		Map<String, String> key = Map.of("BACKUP_PRIVATE_KEY", privateKey);

		Run refused = backup("empty", key, "restore", newest());
		assertThat(refused.exitCode()).isNotZero();
		assertThat(refused.output()).contains("the database holds 1 documents: nothing was changed");

		Run replaced = backup("empty", key, "restore", "--replace", newest());
		assertThat(replaced.exitCode()).as(replaced.output()).isZero();
		assertThat(checksums(empty)).isEqualTo(checksums(source)).doesNotContainKey("leftovers");
	}

	/** A new server: its empty database must not become the newest copy, nor stop the restore. */
	@Test
	void aDatabaseWhereOnlyTheApiWroteIsNotSavedAndGivesWay() {
		assertThat(backup("source", Map.of(), "now").exitCode()).isZero();
		String real = newest();
		empty.getDatabase(DATABASE).getCollection(Collections.JOB_RUNS).insertOne(new Document("_id", "mail-send"));
		empty.getDatabase(DATABASE).getCollection(Collections.FX_RATES).insertOne(new Document("_id", "EUR"));

		Run refused = backup("empty", Map.of(), "now");
		assertThat(refused.exitCode()).isNotZero();
		assertThat(refused.output()).contains("the database is empty");
		assertThat(newest()).isEqualTo(real);

		Run restored = backup("empty", Map.of("BACKUP_PRIVATE_KEY", privateKey), "restore", real);
		assertThat(restored.exitCode()).as(restored.output()).isZero();
		assertThat(checksums(empty)).isEqualTo(checksums(source)).doesNotContainKey(Collections.FX_RATES);
	}

	/** After "backup now" on damaged data, the latest one is the damage. */
	@Test
	void aRestoreWantsAnExactName() {
		assertThat(backup("source", Map.of(), "now").exitCode()).isZero();
		Run refused = backup("empty", Map.of("BACKUP_PRIVATE_KEY", privateKey), "restore", "latest");
		assertThat(refused.exitCode()).isNotZero();
		assertThat(refused.output()).contains("Give the exact name");
	}

	/** The owner is sent to this log by the alert. */
	@Test
	void theLogSaysWhyTheCopyFailed() {
		Run failed = backup("source", Map.of("BACKUP_PUBLIC_KEY", "age1wrong"), "now");
		assertThat(failed.exitCode()).isNotZero();
		assertThat(failed.output()).contains("age1wrong").contains("the copy stopped half-way");
		assertThat(stored("")).isEmpty();
	}

	@Test
	void aBackupThatFailsIsWrittenDown() {
		Run failed = backup("source", Map.of("BACKUP_R2_BUCKET", "no-such-bucket"), "now");
		assertThat(failed.exitCode()).isNotZero();
		assertThat(lastRun().getDate("lastFailureAt")).isNotNull();
		assertThat(lastRun()).doesNotContainKey("lastSuccessAt");
	}

	@Test
	void theServerNeverHoldsThePrivateKey() {
		Run refused = backup("source", Map.of("BACKUP_PUBLIC_KEY", privateKey), "now");
		assertThat(refused.exitCode()).isNotZero();
		assertThat(refused.output()).contains("holds the PRIVATE key").doesNotContain(privateKey);
		assertThat(stored("")).isEmpty();
	}
}
