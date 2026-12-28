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

/** Migration 0022: the keys of the city and craft filters, the dead ratings, the indexes. */
class MarketplaceFiltersMigrationTests extends ApiTest {

	static final String ID = "0022-marketplace-filters";

	ObjectId insert(String collection, Document d) {
		ObjectId id = new ObjectId();
		mongo.getCollection(collection).insertOne(d.append("_id", id).append("userId", new ObjectId()));
		return id;
	}

	Document read(String collection, ObjectId id) {
		return mongo.getCollection(collection).find(new Document("_id", id)).first();
	}

	void forget0022() {
		mongo.remove(Query.query(Criteria.where("name").is(ID)), SchemaMigration.class);
	}

	@Test
	void fillsTheKeysAndRemovesTheDeadRatings() {
		ObjectId artisan = insert(Collections.ARTISANS,
				new Document("city", "Fès").append("craftCategory", "Céramique").append("ratingAverage", 4.5));
		ObjectId noCity = insert(Collections.ARTISANS, new Document("city", null).append("craftCategory", "Tissage"));
		ObjectId guide = insert(Collections.GUIDES, new Document("city", "El Jadida"));
		ObjectId product = insert(Collections.PRODUCTS, new Document("ratingAverage", 0.0).append("ratingCount", 0));
		ObjectId experience = insert(Collections.EXPERIENCES,
				new Document("ratingAverage", 0.0).append("ratingCount", 0).append("bookingsCount", 3));

		forget0022();
		assertThat(migrations.up(true).applied()).containsExactly(ID);
		assertThat(read(Collections.ARTISANS, artisan)).as("dry run writes nothing").doesNotContainKey("cityKey");
		assertThat(read(Collections.PRODUCTS, product)).containsKey("ratingAverage");

		assertThat(migrations.up(false).applied()).containsExactly(ID);
		assertThat(read(Collections.ARTISANS, artisan)).containsEntry("cityKey", "fes")
			.containsEntry("craftKey", "ceramique")
			.as("an artisan's own rating stays")
			.containsEntry("ratingAverage", 4.5);
		assertThat(read(Collections.ARTISANS, noCity)).doesNotContainKey("cityKey").containsEntry("craftKey", "tissage");
		assertThat(read(Collections.GUIDES, guide)).containsEntry("cityKey", "eljadida");
		assertThat(read(Collections.PRODUCTS, product)).doesNotContainKeys("ratingAverage", "ratingCount");
		assertThat(read(Collections.EXPERIENCES, experience)).doesNotContainKeys("ratingAverage", "ratingCount")
			.containsEntry("bookingsCount", 3);

		Document before = read(Collections.ARTISANS, artisan);
		forget0022();
		assertThat(migrations.up(false).ok()).as("a re-run is harmless").isTrue();
		assertThat(read(Collections.ARTISANS, artisan)).isEqualTo(before);
	}

	@Test
	void theCityIndexesReadTheKey() {
		assertThat(indexNames(Collections.ARTISANS)).contains("accountEnabled_cityKey").doesNotContain("accountEnabled_city");
		assertThat(indexNames(Collections.GUIDES)).contains("listed_cityKey").doesNotContain("listed_city");
	}

	List<String> indexNames(String collection) {
		return mongo.getCollection(collection).listIndexes().map(d -> d.getString("name")).into(new ArrayList<>());
	}
}
