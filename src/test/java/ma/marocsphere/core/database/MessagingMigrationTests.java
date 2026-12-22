package ma.marocsphere.core.database;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import ma.marocsphere.support.ApiTest;
import org.junit.jupiter.api.Test;

/** Migration 0008: the conversations' and messages' indexes. */
class MessagingMigrationTests extends ApiTest {

	@Test
	void createsTheIndexes() {
		assertThat(indexNames(Collections.CONVERSATIONS)).contains("direct_unique", "support_open_unique", "client_list",
				"provider_list", "support_inbox");
		assertThat(indexNames(Collections.MESSAGES)).contains("conversation_time");
	}

	List<String> indexNames(String collection) {
		return mongo.getCollection(collection).listIndexes().map(d -> d.getString("name")).into(new ArrayList<>());
	}
}
