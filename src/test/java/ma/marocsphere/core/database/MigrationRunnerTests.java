package ma.marocsphere.core.database;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import ma.marocsphere.TestcontainersConfiguration;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class MigrationRunnerTests {

	@Autowired
	MongoTemplate mongo;

	@Autowired
	MigrationRunner realRunner;

	@BeforeEach
	void cleanDatabase() {
		mongo.getDb().drop();
	}

	/** A migration that inserts one marker document, idempotently. */
	static class MarkerMigration implements Migration {
		final String id;
		int calls;

		MarkerMigration(String id) {
			this.id = id;
		}

		public String id() {
			return id;
		}

		public String description() {
			return "test marker " + id;
		}

		public void apply(Context ctx) {
			calls++;
			if (!ctx.dryRun()) {
				ctx.mongo().getCollection("markers").replaceOne(new Document("_id", id), new Document("_id", id),
						new com.mongodb.client.model.ReplaceOptions().upsert(true));
			}
		}
	}

	static class FailingMigration implements Migration {
		public String id() {
			return "0002-fails";
		}

		public String description() {
			return "always fails";
		}

		public void apply(Context ctx) {
			throw new IllegalStateException("boom");
		}
	}

	@Test
	void realMigrationsApplyOnceAndCreateTheTtlIndex() {
		assertThat(realRunner.status()).extracting(MigrationRunner.Report::status)
			.containsOnly(MigrationRunner.Status.PENDING);

		MigrationRunner.Result first = realRunner.up(false);
		assertThat(first.ok()).isTrue();
		assertThat(first.applied()).contains("0001-token-blacklist-indexes");

		MigrationRunner.Result second = realRunner.up(false);
		assertThat(second.applied()).isEmpty();
		assertThat(realRunner.status()).extracting(MigrationRunner.Report::status)
			.containsOnly(MigrationRunner.Status.APPLIED);

		List<Document> indexes = mongo.getCollection(Collections.TOKEN_BLACKLIST).listIndexes().into(new java.util.ArrayList<>());
		assertThat(indexes).anySatisfy(ix -> {
			assertThat(ix.getString("name")).isEqualTo("expiresAt_ttl");
			assertThat(((Number) ix.get("expireAfterSeconds")).longValue()).isZero();
		});
	}

	@Test
	void runsInIdOrderAndRecordsTheLedger() {
		MarkerMigration b = new MarkerMigration("0002-b");
		MarkerMigration a = new MarkerMigration("0001-a");
		MigrationRunner runner = new MigrationRunner(List.of(b, a), mongo, "test");

		assertThat(runner.up(false).applied()).containsExactly("0001-a", "0002-b");
		assertThat(mongo.getCollection("markers").countDocuments()).isEqualTo(2);

		List<SchemaMigration> rows = mongo.findAll(SchemaMigration.class);
		assertThat(rows).hasSize(2).allSatisfy(r -> {
			assertThat(r.outcome()).isEqualTo(SchemaMigration.Outcome.SUCCESS);
			assertThat(r.environment()).isEqualTo("test");
			assertThat(r.checksum()).hasSize(64);
			assertThat(r.appliedBy()).contains("@");
		});
	}

	@Test
	void dryRunWritesNothing() {
		MarkerMigration a = new MarkerMigration("0001-a");
		MigrationRunner runner = new MigrationRunner(List.of(a), mongo, "test");

		assertThat(runner.up(true).applied()).containsExactly("0001-a");
		assertThat(a.calls).isEqualTo(1);
		assertThat(mongo.getCollection("markers").countDocuments()).isZero();
		assertThat(mongo.findAll(SchemaMigration.class)).isEmpty();
		assertThat(runner.status().getFirst().status()).isEqualTo(MigrationRunner.Status.PENDING);
	}

	@Test
	void stopsAtTheFirstFailureAndRetriesItNextTime() {
		MarkerMigration first = new MarkerMigration("0001-a");
		MarkerMigration after = new MarkerMigration("0003-c");
		MigrationRunner runner = new MigrationRunner(List.of(first, new FailingMigration(), after), mongo, "test");

		MigrationRunner.Result result = runner.up(false);
		assertThat(result.ok()).isFalse();
		assertThat(result.failedId()).isEqualTo("0002-fails");
		assertThat(result.applied()).containsExactly("0001-a");
		assertThat(after.calls).isZero();
		assertThat(runner.status()).extracting(MigrationRunner.Report::status)
			.containsExactly(MigrationRunner.Status.APPLIED, MigrationRunner.Status.FAILED,
					MigrationRunner.Status.PENDING);

		// The failure is recorded, and the next `up` tries it again (and not the applied one).
		runner.up(false);
		assertThat(first.calls).isEqualTo(1);
		assertThat(mongo.findAll(SchemaMigration.class)).hasSize(3);
	}

	@Test
	void appliedIsPerEnvironment() {
		new MigrationRunner(List.of(new MarkerMigration("0001-a")), mongo, "staging").up(false);
		MigrationRunner prod = new MigrationRunner(List.of(new MarkerMigration("0001-a")), mongo, "production");
		assertThat(prod.status().getFirst().status()).isEqualTo(MigrationRunner.Status.PENDING);
	}

	@Test
	void duplicateIdsAreRefused() {
		org.assertj.core.api.Assertions
			.assertThatThrownBy(() -> new MigrationRunner(
					List.of(new MarkerMigration("0001-a"), new MarkerMigration("0001-a")), mongo, "test"))
			.isInstanceOf(IllegalStateException.class);
	}
}
