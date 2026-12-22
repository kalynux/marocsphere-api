package ma.marocsphere.core.database;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import ma.marocsphere.modules.artisans.repositories.ArtisanRepository;
import ma.marocsphere.support.ApiTest;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;

/** Migration 0007: artisans and guides get a {@code version}, and the 3.6 collections their indexes. */
class ReviewsFavoritesNotificationsMigrationTests extends ApiTest {

	static final String ID = "0007-reviews-favorites-notifications";

	@Autowired
	ArtisanRepository artisans;

	void forget0007() {
		mongo.remove(Query.query(Criteria.where("name").is(ID)), SchemaMigration.class);
	}

	Object versionOf(String collection, ObjectId id) {
		return mongo.getCollection(collection).find(new Document("_id", id)).first().get("version");
	}

	@Test
	void backfillsTheVersionOnlyWhereMissingSoSavesUpdate() {
		ObjectId old = new ObjectId();
		ObjectId versioned = new ObjectId();
		ObjectId guide = new ObjectId();
		mongo.getCollection(Collections.ARTISANS).insertOne(new Document("_id", old).append("userId", new ObjectId())
			.append("accountEnabled", true));
		mongo.getCollection(Collections.ARTISANS).insertOne(new Document("_id", versioned).append("version", 7L));
		mongo.getCollection(Collections.GUIDES).insertOne(new Document("_id", guide).append("userId", new ObjectId()));

		forget0007();
		assertThat(migrations.up(true).applied()).containsExactly(ID);
		assertThat(versionOf(Collections.ARTISANS, old)).as("dry run writes nothing").isNull();

		assertThat(migrations.up(false).applied()).containsExactly(ID);
		assertThat(versionOf(Collections.ARTISANS, old)).isEqualTo(0L);
		assertThat(versionOf(Collections.ARTISANS, versioned)).isEqualTo(7L);
		assertThat(versionOf(Collections.GUIDES, guide)).isEqualTo(0L);

		// Without the backfill this save would insert a second document with the same _id.
		artisans.save(artisans.findById(old.toHexString()).orElseThrow());
		assertThat(versionOf(Collections.ARTISANS, old)).isEqualTo(1L);

		forget0007();
		assertThat(migrations.up(false).ok()).as("a re-run is harmless").isTrue();
	}

	@Test
	void createsTheIndexes() {
		assertThat(indexNames(Collections.REVIEWS)).contains("client_target_unique", "target", "admin");
		assertThat(indexNames(Collections.PLATFORM_REVIEWS)).contains("user_unique", "status");
		assertThat(indexNames(Collections.FAVORITES)).contains("client_item_unique", "client_own");
		assertThat(indexNames(Collections.NOTIFICATIONS)).contains("user_own", "user_unread");
	}

	List<String> indexNames(String collection) {
		return mongo.getCollection(collection).listIndexes().map(d -> d.getString("name")).into(new ArrayList<>());
	}
}
