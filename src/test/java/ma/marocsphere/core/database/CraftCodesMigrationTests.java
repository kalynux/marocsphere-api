package ma.marocsphere.core.database;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.modules.artisans.models.Craft;
import ma.marocsphere.support.ApiTest;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;

/** Migration 0025: the crafts typed by artisans become codes (P4.3, D-92). */
class CraftCodesMigrationTests extends ApiTest {

	static final String ID = "0025-craft-codes";

	/**
	 * The eight words of the two apps' lists, the seed's, the same ones written otherwise, the person's trade
	 * and the French texts the documents suggest. Together: rebuilding the database for each takes minutes.
	 */
	static final Map<String, List<String>> TYPED = Map.ofEntries(
			Map.entry("CARPETS", List.of("Tapis", "Rugs")),
			Map.entry("WEAVING", List.of("Tissage", "tisserande")),
			Map.entry("EMBROIDERY", List.of("Broderie", "Brodeuse")),
			Map.entry("POTTERY", List.of("Poterie", "CÉRAMIQUE", "Potière", "Poterie et céramique")),
			Map.entry("ZELLIGE", List.of("Zellige", "Mosaïque")),
			Map.entry("LEATHERWORK", List.of("Maroquinerie", "  cuir ", "Maroquinier")),
			Map.entry("JEWELRY", List.of("Bijouterie", "Bijoutière")),
			Map.entry("WOODWORK", List.of("Menuiserie", "Menuisier", "Ébéniste")),
			Map.entry("METALWORK", List.of("Dinanderie", "Dinanderie et ferronnerie")),
			Map.entry("BASKETRY", List.of("Vannerie", "Vannier")),
			Map.entry("MUSICAL_INSTRUMENTS", List.of("Instruments de musique", "Luthier")),
			Map.entry("COSMETICS", List.of("Huile d'argan", "Cosmétiques naturels")),
			Map.entry("FOOD", List.of("Produits du terroir", "Épices")),
			Map.entry("OTHER", List.of("Autre", "Autre métier", "Souffleur de verre", "")));

	ObjectId artisan(Document craft) {
		ObjectId id = new ObjectId();
		Document profile = new Document("_id", id).append("version", 0L)
			.append("userId", new ObjectId(user(Role.ARTISAN).getId()))
			.append("accountEnabled", true)
			.append("craftKey", "a key")
			.append("city", "Fès")
			.append("cityKey", "fes");
		profile.putAll(craft);
		mongo.getCollection(Collections.ARTISANS).insertOne(profile);
		return id;
	}

	ObjectId artisan(String craft) {
		return artisan(new Document("craftCategory", craft));
	}

	Document read(ObjectId id) {
		return mongo.getCollection(Collections.ARTISANS).find(new Document("_id", id)).first();
	}

	void migrateAgain() {
		forget0025();
		assertThat(migrations.up(false).applied()).containsExactly(ID);
	}

	void forget0025() {
		mongo.remove(Query.query(Criteria.where("name").is(ID)), SchemaMigration.class);
	}

	@Test
	void aTypedCraftBecomesItsCodeAndACodeStaysItself() {
		Map<String, ObjectId> ids = new LinkedHashMap<>();
		Map<String, String> expected = new LinkedHashMap<>();
		TYPED.forEach((code, words) -> words.forEach(word -> expected.put(word, code)));
		Stream.of(Craft.values()).forEach(craft -> expected.put(craft.name(), craft.name()));
		expected.keySet().forEach(word -> ids.put(word, artisan(word)));

		migrateAgain();

		assertThat(ids.keySet().stream().collect(Collectors.toMap(w -> w, w -> read(ids.get(w)).getString("craftCategory"))))
			.isEqualTo(expected);
		assertThat(ids.values()).allSatisfy(id -> assertThat(read(id)).doesNotContainKey("craftKey")
			.as("the city's key stays")
			.containsEntry("cityKey", "fes"));
		assertThat(TYPED.keySet()).as("a word for each craft")
			.containsExactlyInAnyOrderElementsOf(Stream.of(Craft.values()).map(Craft::name).toList());
	}

	/** What the migration is for: the API reads them, and one craft is one choice, however it was written. */
	@Test
	void visitorsReadAndFindTheArtisansMigrated() throws Exception {
		ObjectId potter = artisan("Poterie");
		artisan("Céramique");
		artisan("Tapis");

		migrateAgain();

		getAs(null, "/api/public/artisans/" + potter).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.craftCategory").value("POTTERY"));
		getAs(null, "/api/public/artisans?craftCategory=POTTERY").andExpect(jsonPath("$.data", hasSize(2)));
		getAs(null, "/api/public/artisans/filters")
			.andExpect(jsonPath("$.data.crafts[*].value", contains("CARPETS", "POTTERY")))
			.andExpect(jsonPath("$.data.crafts[*].count", contains(1, 2)));
	}

	@Test
	void aDryRunWritesNothingAndASecondRunChangesNothing() {
		ObjectId potter = artisan("Poterie");
		ObjectId empty = artisan(new Document("craftCategory", null));
		ObjectId missing = artisan(new Document());

		forget0025();
		Document stored = read(potter);
		assertThat(migrations.up(true).applied()).containsExactly(ID);
		assertThat(read(potter)).as("dry run").isEqualTo(stored);

		assertThat(migrations.up(false).applied()).containsExactly(ID);
		Document migrated = read(potter);
		assertThat(migrated).containsEntry("craftCategory", "POTTERY");
		assertThat(read(empty)).as("no craft was typed: none is invented").containsEntry("craftCategory", null);
		assertThat(read(missing)).doesNotContainKeys("craftCategory", "craftKey");

		migrateAgain();
		assertThat(read(potter)).isEqualTo(migrated);
	}
}
