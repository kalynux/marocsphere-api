package ma.marocsphere.core.database;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import com.mongodb.ExplainVerbosity;
import ma.marocsphere.support.ApiTest;
import org.bson.Document;
import org.junit.jupiter.api.Test;

/** Migration 0016: the staff lists of products and experiences read an index, not every listing. */
class CatalogModerationMigrationTests extends ApiTest {

	static final List<String> COLLECTIONS = List.of(Collections.PRODUCTS, Collections.EXPERIENCES);

	static final int LISTINGS = 60;

	/** The staff list's own order: newest first, {@code _id} between two of the same moment. */
	static final Document ORDER = new Document("createdAt", -1).append("_id", -1);

	void listings(String collection, int hidden) {
		Instant start = Instant.parse("2027-01-01T00:00:00Z");
		List<Document> all = new ArrayList<>();
		for (int i = 0; i < LISTINGS; i++) {
			Document d = new Document("createdAt", Date.from(start.plus(Duration.ofHours(i))));
			if (i < hidden) {
				d.append("hiddenAt", Date.from(start.plus(Duration.ofDays(30))));
			}
			all.add(d);
		}
		mongo.getCollection(collection).insertMany(all);
	}

	Document explain(String collection, Document filter) {
		return mongo.getCollection(collection).find(filter).sort(ORDER).limit(10)
			.explain(ExplainVerbosity.EXECUTION_STATS);
	}

	static int examined(Document explained) {
		return explained.get("executionStats", Document.class).getInteger("totalDocsExamined");
	}

	@Test
	void theNewestFirstListReadsOnePageInOrder() {
		for (String collection : COLLECTIONS) {
			listings(collection, 0);
			Document explained = explain(collection, new Document("deletedAt", null));
			assertThat(explained.get("queryPlanner", Document.class).get("winningPlan", Document.class).toJson())
				.as(collection).contains("staff_newest").doesNotContain("\"SORT\"");
			assertThat(examined(explained)).as(collection).isEqualTo(10);
		}
	}

	@Test
	void theHiddenListReadsOnlyTheHiddenOnes() {
		for (String collection : COLLECTIONS) {
			listings(collection, 3);
			Document explained = explain(collection,
					new Document("deletedAt", null).append("hiddenAt", new Document("$ne", null)));
			assertThat(examined(explained)).as(collection).isEqualTo(3);
		}
	}
}
