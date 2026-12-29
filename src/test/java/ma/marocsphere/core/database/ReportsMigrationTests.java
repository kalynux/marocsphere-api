package ma.marocsphere.core.database;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import ma.marocsphere.support.ApiTest;
import org.bson.Document;
import org.junit.jupiter.api.Test;

/** Migration 0027: the indexes of the report cases. */
class ReportsMigrationTests extends ApiTest {

	@Test
	void createsTheIndexes() {
		List<Document> indexes = mongo.getCollection(Collections.REPORT_CASES).listIndexes().into(new ArrayList<>());
		assertThat(indexes).extracting(d -> d.getString("name"))
			.contains("open_item_unique", "queue", "decided", "owner", "job_erase");
		assertThat(indexes).filteredOn(d -> "open_item_unique".equals(d.getString("name")))
			.singleElement()
			.satisfies(d -> assertThat(d.getBoolean("unique")).isTrue());
	}
}
