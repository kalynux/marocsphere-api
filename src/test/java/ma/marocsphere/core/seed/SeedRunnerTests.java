package ma.marocsphere.core.seed;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.Date;
import java.util.List;

import ma.marocsphere.TestcontainersConfiguration;
import ma.marocsphere.config.AppProperties;
import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.database.Collections;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class SeedRunnerTests {

	static final String PASSWORD = "seed-password-for-tests";

	@Autowired
	MongoTemplate mongo;

	@Autowired
	SeedRunner runner;

	@Autowired
	List<SeedSet> sets;

	@BeforeEach
	void cleanDatabase() {
		mongo.getDb().drop();
	}

	long count(String collection) {
		return mongo.getCollection(collection).countDocuments();
	}

	@Test
	void seedsOneAccountPerRoleWithProfiles() {
		SeedRunner.Result result = runner.run(false, PASSWORD);

		assertThat(result.ok()).isTrue();
		assertThat(result.sets()).extracting(SeedRunner.SetReport::id)
			.containsExactly("01-cooperatives", "02-accounts", "03-landmarks", "04-products",
					"05-experiences", "06-availability", "07-feedback", "08-messaging", "09-itineraries", "10-assistant",
					"11-cart", "12-payout-accounts", "13-preview-catalogue");
		List<String> roles = mongo.getCollection(Collections.USERS).distinct("role", String.class).into(new java.util.ArrayList<>());
		assertThat(roles).containsExactlyInAnyOrderElementsOf(Arrays.stream(Role.values()).map(Role::name).toList());
		assertThat(count(Collections.USERS)).isEqualTo(13);
		assertThat(count(Collections.CLIENTS)).isEqualTo(2);
		assertThat(count(Collections.ARTISANS)).isEqualTo(3);
		assertThat(count(Collections.GUIDES)).isEqualTo(2);
		assertThat(count(Collections.DMCS)).isEqualTo(1);
		assertThat(count(Collections.SUPPORT_AGENTS)).isEqualTo(1);
		assertThat(count(Collections.COOPERATIVES)).isEqualTo(3);
		assertThat(count(Collections.LANDMARKS)).isEqualTo(10);
		assertThat(count(Collections.PRODUCTS)).isEqualTo(6);
		assertThat(count(Collections.EXPERIENCES)).isEqualTo(4);
		assertThat(count(Collections.AVAILABILITY_RULES)).isEqualTo(7);
		assertThat(count(Collections.PLATFORM_REVIEWS)).isEqualTo(3);
		assertThat(count(Collections.FAVORITES)).isEqualTo(4);
		assertThat(count(Collections.CONVERSATIONS)).isEqualTo(2);
		assertThat(count(Collections.MESSAGES)).isEqualTo(4);
		assertThat(count(Collections.ITINERARIES)).isEqualTo(1);
		assertThat(count(Collections.ASSISTANT_CONVERSATIONS)).isEqualTo(1);
		assertThat(count(Collections.ASSISTANT_MESSAGES)).isEqualTo(4);
		assertThat(count(Collections.CARTS)).isEqualTo(1);
		assertThat(count(Collections.PAYOUT_ACCOUNTS)).isEqualTo(2);
	}

	@Test
	void secondRunChangesNothing() {
		runner.run(false, PASSWORD);
		Document admin = mongo.getCollection(Collections.USERS).find(new Document("email", "admin@marocsphere.test")).first();

		SeedRunner.Result second = runner.run(false, "another-password-entirely");

		assertThat(second.ok()).isTrue();
		assertThat(second.sets()).allSatisfy(r -> assertThat(r.inserted()).isZero());
		Document again = mongo.getCollection(Collections.USERS).find(new Document("email", "admin@marocsphere.test")).first();
		assertThat(again).isEqualTo(admin); // same hash, same timestamps: not rewritten
	}

	@Test
	void neverOverwritesAnEditedDocument() {
		runner.run(false, PASSWORD);
		mongo.getCollection(Collections.USERS)
			.updateOne(new Document("email", "client1@marocsphere.test"), new Document("$set", new Document("firstName", "Edited")));

		runner.run(false, PASSWORD);

		Document client = mongo.getCollection(Collections.USERS).find(new Document("email", "client1@marocsphere.test")).first();
		assertThat(client.getString("firstName")).isEqualTo("Edited");
	}

	@Test
	void seededAccountsLogInWithSeedPassword() {
		runner.run(false, PASSWORD);
		Document guide = mongo.getCollection(Collections.USERS).find(new Document("email", "guide1@marocsphere.test")).first();

		assertThat(new BCryptPasswordEncoder().matches(PASSWORD, guide.getString("passwordHash"))).isTrue();
		assertThat(guide.get("createdAt")).isInstanceOf(Date.class);
	}

	@Test
	void profilesPointAtTheirUserAndCooperativeAsObjectIds() {
		runner.run(false, PASSWORD);
		Document artisan = mongo.getCollection(Collections.ARTISANS).find(new Document("_id", SeedIds.of(SeedIds.ARTISANS, 1))).first();

		assertThat(artisan.get("userId")).isEqualTo(SeedIds.of(SeedIds.USERS, 6));
		assertThat(artisan).as("the public filters read the keys").containsEntry("cityKey", "safi").containsEntry("craftKey", "poterie");
		assertThat(artisan.get("cooperativeId")).isEqualTo(SeedIds.of(SeedIds.COOPERATIVES, 1));
		assertThat(mongo.getCollection(Collections.COOPERATIVES).countDocuments(new Document("_id", artisan.get("cooperativeId"))))
			.isEqualTo(1);
	}

	@Test
	void landmarksAreGeoJsonPointsWithLongitudeFirst() {
		runner.run(false, PASSWORD);
		Document jemaa = mongo.getCollection(Collections.LANDMARKS).find(new Document("_id", SeedIds.of(SeedIds.LANDMARKS, 1))).first();
		Document location = jemaa.get("location", Document.class);

		assertThat(location.getString("type")).isEqualTo("Point");
		assertThat(location.getList("coordinates", Double.class)).containsExactly(-7.9891, 31.6258);
	}

	@Test
	void dryRunWritesNothing() {
		SeedRunner.Result result = runner.run(true, PASSWORD);

		assertThat(result.ok()).isTrue();
		assertThat(result.sets()).anySatisfy(r -> assertThat(r.inserted()).isPositive());
		assertThat(count(Collections.USERS)).isZero();
		assertThat(count(Collections.LANDMARKS)).isZero();
	}

	@Test
	void refusesInProductionAndWritesNothing() {
		SeedRunner production = new SeedRunner(sets, mongo, new AppProperties("production"));

		SeedRunner.Result result = production.run(false, PASSWORD);

		assertThat(production.run(false, true, PASSWORD).ok()).isFalse(); // --preview opens nothing here
		assertThat(result.ok()).isFalse();
		assertThat(result.refusal()).contains("production");
		assertThat(mongo.getDb().listCollectionNames().into(new java.util.ArrayList<>())).isEmpty();
	}

	/** A preview is on the internet: nothing goes in unless it was asked for (D-89). */
	@Test
	void refusesInPreviewWithoutTheFlagAndWritesNothing() {
		SeedRunner.Result result = new SeedRunner(sets, mongo, new AppProperties("preview")).run(false, PASSWORD);

		assertThat(result.ok()).isFalse();
		assertThat(result.refusal()).contains("preview");
		assertThat(mongo.getDb().listCollectionNames().into(new java.util.ArrayList<>())).isEmpty();
	}

	@Test
	void aPreviewGetsTheCatalogueWithoutAnyStaffAccount() {
		SeedRunner.Result result = new SeedRunner(sets, mongo, new AppProperties("preview")).run(false, true, PASSWORD);

		assertThat(result.ok()).isTrue();
		assertThat(mongo.getCollection(Collections.USERS).distinct("role", String.class).into(new java.util.ArrayList<>()))
			.containsExactlyInAnyOrder("CLIENT", "ARTISAN", "GUIDE", "DMC");
		assertThat(count(Collections.SUPPORT_AGENTS)).isZero();
		// The small catalogue, then the preview's own (PreviewCatalogueSeed).
		assertThat(count(Collections.LANDMARKS)).isEqualTo(10 + 49);
		assertThat(count(Collections.GUIDES)).isEqualTo(2 + 16);
		assertThat(count(Collections.EXPERIENCES)).isEqualTo(4 + 29);
		assertThat(count(Collections.ARTISANS)).isEqualTo(3 + 10);
		assertThat(count(Collections.PRODUCTS)).isEqualTo(6 + 16);
		assertThat(count(Collections.AVAILABILITY_RULES)).isEqualTo(7 + 16 + 29);
	}

	@Test
	void refusesWithoutAStrongEnoughPassword() {
		assertThat(runner.run(false, null).refusal()).contains("SEED_PASSWORD");
		assertThat(runner.run(false, "short").refusal()).contains("at least 12");
		assertThat(count(Collections.USERS)).isZero();
	}
}
