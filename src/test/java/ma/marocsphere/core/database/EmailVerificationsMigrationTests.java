package ma.marocsphere.core.database;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.database.migrations.M0020EmailVerifications;
import ma.marocsphere.core.seed.SeedIds;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.support.ApiTest;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;

/** Migration 0020: the accounts made before the confirmation of addresses. */
class EmailVerificationsMigrationTests extends ApiTest {

	@Autowired
	M0020EmailVerifications migration;

	User before(Role role) {
		User u = user(role);
		u.setEmailVerifiedAt(null);
		return users.save(u);
	}

	void run(boolean dryRun) {
		migration.apply(new Migration.Context(mongo, dryRun, LoggerFactory.getLogger(getClass())));
	}

	Instant confirmedAt(String id) {
		return users.findById(id).orElseThrow().getEmailVerifiedAt();
	}

	@Test
	void staffAndSeededAccountsAreConfirmedTheOthersAreNot() {
		User admin = before(Role.ADMIN);
		User client = before(Role.CLIENT);
		String seeded = SeedIds.of(SeedIds.USERS, 4).toHexString();
		mongo.getCollection(Collections.USERS)
			.insertOne(new Document("_id", SeedIds.of(SeedIds.USERS, 4)).append("email", "client1@marocsphere.test")
				.append("role", "CLIENT").append("status", "ENABLED"));

		run(true);
		assertThat(confirmedAt(admin.getId())).as("a dry run changes nothing").isNull();

		run(false);
		Instant first = confirmedAt(admin.getId());
		assertThat(first).isNotNull();
		assertThat(confirmedAt(seeded)).isNotNull();
		assertThat(confirmedAt(client.getId())).isNull();

		run(false);
		assertThat(confirmedAt(admin.getId())).as("run twice, it changes nothing").isEqualTo(first);
	}

	@Test
	void theLinksAreFoundAndRemovedByIndexes() {
		assertThat(mongo.indexOps(Collections.EMAIL_VERIFICATIONS).getIndexInfo()).extracting("name")
			.contains("tokenHash_unique", "userId", "expiresAt_ttl");
	}
}
