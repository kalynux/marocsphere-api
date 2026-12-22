package ma.marocsphere.core.database;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import ma.marocsphere.support.ApiTest;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;

/** Migration 0003: {@code accountEnabled} filled from the account, and the public-list indexes. */
class PublicProfilesMigrationTests extends ApiTest {

	static final String ID = "0003-public-profiles";

	ObjectId account(String role, String status) {
		ObjectId id = new ObjectId();
		mongo.getCollection(Collections.USERS)
			.insertOne(new Document("_id", id).append("email", id + "@example.test").append("role", role)
				.append("status", status));
		return id;
	}

	void profile(String collection, ObjectId userId) {
		mongo.getCollection(collection).insertOne(new Document("userId", userId));
	}

	Boolean enabledOf(String collection, ObjectId userId) {
		return mongo.getCollection(collection).find(new Document("userId", userId)).first().getBoolean("accountEnabled");
	}

	void forget0003() {
		mongo.remove(Query.query(Criteria.where("name").is(ID)), SchemaMigration.class);
	}

	@Test
	void fillsTheFlagFromTheAccountStatusOnlyWhereMissing() {
		ObjectId enabled = account("ARTISAN", "ENABLED");
		ObjectId suspended = account("ARTISAN", "SUSPENDED");
		ObjectId closedGuide = account("GUIDE", "CLOSED");
		ObjectId guide = account("GUIDE", "ENABLED");
		profile(Collections.ARTISANS, enabled);
		profile(Collections.ARTISANS, suspended);
		profile(Collections.GUIDES, closedGuide);
		profile(Collections.GUIDES, guide);
		// Already set: left alone even though the account says otherwise.
		mongo.getCollection(Collections.GUIDES)
			.updateOne(new Document("userId", guide), new Document("$set", new Document("accountEnabled", false)));

		forget0003();
		assertThat(migrations.up(true).applied()).containsExactly(ID);
		assertThat(enabledOf(Collections.ARTISANS, enabled)).as("dry run writes nothing").isNull();

		assertThat(migrations.up(false).applied()).containsExactly(ID);
		assertThat(enabledOf(Collections.ARTISANS, enabled)).isTrue();
		assertThat(enabledOf(Collections.ARTISANS, suspended)).isFalse();
		assertThat(enabledOf(Collections.GUIDES, closedGuide)).isFalse();
		assertThat(enabledOf(Collections.GUIDES, guide)).isFalse();

		forget0003();
		assertThat(migrations.up(false).ok()).as("a re-run is harmless").isTrue();
	}

	@Test
	void createsTheMarketplaceIndexes() {
		assertThat(indexNames(Collections.ARTISANS)).contains("accountEnabled_city");
		assertThat(indexNames(Collections.GUIDES)).contains("listed_city");
	}

	List<String> indexNames(String collection) {
		return mongo.getCollection(collection).listIndexes().map(d -> d.getString("name")).into(new ArrayList<>());
	}
}
