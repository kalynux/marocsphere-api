package ma.marocsphere.core.database;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import ma.marocsphere.support.ApiTest;
import org.junit.jupiter.api.Test;

/** Migration 0016: the indexes of the staff lists of products and experiences. */
class CatalogModerationMigrationTests extends ApiTest {

	@Test
	void createsTheIndexes() {
		for (String collection : List.of(Collections.PRODUCTS, Collections.EXPERIENCES)) {
			assertThat(mongo.getCollection(collection).listIndexes().map(d -> d.getString("name")).into(new ArrayList<>()))
				.contains("staff_newest", "staff_hidden");
		}
	}
}
