package ma.marocsphere.modules.experiences;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.database.Collections;
import ma.marocsphere.modules.experiences.repositories.ExperienceRepository;
import ma.marocsphere.modules.guides.models.CertificationStatus;
import ma.marocsphere.modules.guides.models.Guide;
import ma.marocsphere.modules.guides.repositories.GuideRepository;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.support.ApiTest;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** {@code /api/guide/experiences} and the experiences marketplace (3.4). */
class ExperienceControllerTests extends ApiTest {

	@Autowired
	GuideRepository guides;

	@Autowired
	ExperienceRepository experiences;

	User guide;

	String guideId;

	@BeforeEach
	void aListedGuide() {
		guide = user(Role.GUIDE);
		guideId = guides.save(listed(new Guide(guide.getId(), "Marrakech", List.of("fr", "en")))).getId();
	}

	static Guide listed(Guide g) {
		g.setCertificationStatus(CertificationStatus.CERTIFIED);
		g.setAvailable(true);
		return g;
	}

	User anotherGuide(boolean certified) {
		User other = user(Role.GUIDE);
		Guide g = new Guide(other.getId(), "Fès", List.of("fr"));
		guides.save(certified ? listed(g) : g);
		return other;
	}

	static String experience(String title, String category, String city, long price) {
		return """
				{"title":"%s","description":"Souks and hidden workshops","category":"%s","city":"%s",
				 "meetingPoint":"Café de France, Jemaa el-Fna","durationMinutes":180,"languages":["fr","en"],
				 "included":[" Mint tea "],"notIncluded":["Lunch"],"program":"Square\\nSouks","maxParticipants":8,
				 "pricePerPerson":%d}"""
			.formatted(title, category, city, price);
	}

	String create(User as, String json) throws Exception {
		return read(postAs(as, "/api/guide/experiences", json).andExpect(status().isCreated()), "$.data.id");
	}

	String published(User as, String json) throws Exception {
		String id = create(as, json);
		postAs(as, "/api/guide/experiences/" + id + "/publish", null).andExpect(status().isOk());
		return id;
	}

	String published(String title, String category, String city, long price) throws Exception {
		return published(guide, experience(title, category, city, price));
	}

	// ── The guide's own ──────────────────────────────────────────────────────

	@Test
	void aNewExperienceIsADraftWithItsDetails() throws Exception {
		postAs(guide, "/api/guide/experiences", experience("Médina walk", "CULTURAL", "Marrakech", 30_000))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.status").value("DRAFT"))
			.andExpect(jsonPath("$.data.onMarketplace").value(false))
			.andExpect(jsonPath("$.data.publishProblems", hasSize(0)))
			.andExpect(jsonPath("$.data.pricePerPerson").value(30_000))
			.andExpect(jsonPath("$.data.currency").value("MAD"))
			.andExpect(jsonPath("$.data.minNoticeHours").value(24))
			.andExpect(jsonPath("$.data.included[0]").value("Mint tea"))
			.andExpect(jsonPath("$.data.languages", contains("fr", "en")))
			.andExpect(jsonPath("$.data.meetingPoint").value("Café de France, Jemaa el-Fna"))
			.andExpect(jsonPath("$.data.images", hasSize(0)))
			.andExpect(jsonPath("$.data.bookingsCount").value(0));
	}

	@Test
	void aDraftMayBeIncompleteButCannotBePublished() throws Exception {
		String id = read(postAs(guide, "/api/guide/experiences", "{\"title\":\"Hike\",\"category\":\"NATURE\"}")
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.publishProblems", hasSize(5))), "$.data.id");
		postAs(guide, "/api/guide/experiences/" + id + "/publish", null).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("EXPERIENCE_NOT_PUBLISHABLE"))
			.andExpect(jsonPath("$.error.details.problems", hasSize(5)));

		postAs(guide, "/api/guide/experiences", """
				{"title":"","category":"NATURE","durationMinutes":5,"languages":["French"],"maxParticipants":0,
				 "pricePerPerson":50,"included":[""]}""")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.title").exists())
			.andExpect(jsonPath("$.error.details.fields.durationMinutes").exists())
			.andExpect(jsonPath("$.error.details.fields['languages[0]']").exists())
			.andExpect(jsonPath("$.error.details.fields.maxParticipants").exists())
			.andExpect(jsonPath("$.error.details.fields.pricePerPerson").exists())
			.andExpect(jsonPath("$.error.details.fields['included[0]']").exists());
		postAs(guide, "/api/guide/experiences", "{\"title\":\"X\",\"category\":\"SKYDIVING\"}")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("REQUEST_MALFORMED"));
	}

	@Test
	void publishingAndUnpublishing() throws Exception {
		String id = create(guide, experience("Médina walk", "CULTURAL", "Marrakech", 30_000));
		postAs(guide, "/api/guide/experiences/" + id + "/publish", null).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.status").value("PUBLISHED"))
			.andExpect(jsonPath("$.data.publishedAt").exists())
			.andExpect(jsonPath("$.data.onMarketplace").value(true));
		// A published experience cannot lose what publishing needs: unpublish first.
		putAs(guide, "/api/guide/experiences/" + id, "{\"title\":\"Médina walk\",\"category\":\"CULTURAL\"}")
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("EXPERIENCE_NOT_PUBLISHABLE"));
		putAs(guide, "/api/guide/experiences/" + id, experience("Old médina", "HISTORICAL", "Marrakech", 32_000))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.title").value("Old médina"))
			.andExpect(jsonPath("$.data.status").value("PUBLISHED"));
		postAs(guide, "/api/guide/experiences/" + id + "/unpublish", null).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.status").value("UNPUBLISHED"))
			.andExpect(jsonPath("$.data.onMarketplace").value(false));
		getAs(guide, "/api/guide/experiences?status=UNPUBLISHED").andExpect(jsonPath("$.data", hasSize(1)));
		getAs(guide, "/api/guide/experiences?status=PUBLISHED").andExpect(jsonPath("$.data", hasSize(0)));
		postAs(guide, "/api/guide/experiences/" + id + "/publish", null)
			.andExpect(jsonPath("$.data.status").value("PUBLISHED"));
	}

	@Test
	void anotherGuidesExperienceDoesNotExistForMe() throws Exception {
		String id = create(guide, experience("Mine", "CULTURAL", "Marrakech", 1000));
		User other = anotherGuide(true);
		getAs(other, "/api/guide/experiences/" + id).andExpect(status().isNotFound());
		putAs(other, "/api/guide/experiences/" + id, experience("Stolen", "CULTURAL", "Fès", 1000))
			.andExpect(status().isNotFound());
		postAs(other, "/api/guide/experiences/" + id + "/publish", null).andExpect(status().isNotFound());
		deleteAs(other, "/api/guide/experiences/" + id).andExpect(status().isNotFound());
		getAs(other, "/api/guide/experiences").andExpect(jsonPath("$.data", hasSize(0)));
		getAs(guide, "/api/guide/experiences/" + id).andExpect(jsonPath("$.data.title").value("Mine"));
		getAs(guide, "/api/guide/experiences/nope").andExpect(status().isNotFound());
	}

	@Test
	void onlyGuidesManageExperiences() throws Exception {
		getAs(null, "/api/guide/experiences").andExpect(status().isUnauthorized());
		getAs(user(Role.ARTISAN), "/api/guide/experiences").andExpect(status().isForbidden());
		postAs(user(Role.ADMIN), "/api/guide/experiences", experience("X", "OTHER", "Rabat", 1000))
			.andExpect(status().isForbidden());
	}

	@Test
	void deletingHidesTheExperienceEverywhere() throws Exception {
		String id = published("Gone", "CULTURAL", "Marrakech", 1000);
		deleteAs(guide, "/api/guide/experiences/" + id).andExpect(status().isOk())
			.andExpect(jsonPath("$.message").value("Experience deleted"));
		assertThat(experiences.findById(id).orElseThrow().getDeletedAt()).isNotNull();
		getAs(guide, "/api/guide/experiences/" + id).andExpect(status().isNotFound());
		getAs(guide, "/api/guide/experiences").andExpect(jsonPath("$.data", hasSize(0)));
		getAs(null, "/api/public/experiences/" + id).andExpect(status().isNotFound());
	}

	// ── Marketplace ──────────────────────────────────────────────────────────

	@Test
	void onlyPublishedExperiencesArePublic() throws Exception {
		String live = published("Live", "CULINARY", "Marrakech", 55_000);
		String draft = create(guide, experience("Draft", "CULINARY", "Marrakech", 1000));
		String hidden = published("Hidden", "CULINARY", "Marrakech", 1000);
		postAs(guide, "/api/guide/experiences/" + hidden + "/unpublish", null);

		getAs(null, "/api/public/experiences").andExpect(status().isOk())
			.andExpect(jsonPath("$.meta.total").value(1))
			.andExpect(jsonPath("$.data[0].id").value(live))
			.andExpect(jsonPath("$.data[0].pricePerPerson").value(55_000))
			.andExpect(jsonPath("$.data[0].guide.id").value(guideId))
			.andExpect(jsonPath("$.data[0].guide.firstName").value("Test"))
			.andExpect(jsonPath("$.data[0].guide.city").value("Marrakech"))
			.andExpect(jsonPath("$.data[0].coverUrl").doesNotExist());
		getAs(null, "/api/public/experiences/" + live).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.status").doesNotExist())
			.andExpect(jsonPath("$.data.publishProblems").doesNotExist())
			.andExpect(jsonPath("$.data.meetingPoint").value("Café de France, Jemaa el-Fna"))
			.andExpect(jsonPath("$.data.program").value("Square\nSouks"))
			.andExpect(jsonPath("$.data.notIncluded[0]").value("Lunch"));
		getAs(null, "/api/public/experiences/" + draft).andExpect(status().isNotFound());
		getAs(null, "/api/public/experiences/" + hidden).andExpect(status().isNotFound());
		getAs(null, "/api/public/experiences/nope").andExpect(status().isNotFound());
	}

	@Test
	void aGuideWhoIsNotListedHasNoPublicExperiences() throws Exception {
		User pending = anotherGuide(false);
		String id = published(pending, experience("Not yet", "CULTURAL", "Fès", 1000));
		getAs(pending, "/api/guide/experiences/" + id).andExpect(jsonPath("$.data.status").value("PUBLISHED"))
			.andExpect(jsonPath("$.data.onMarketplace").value(false));
		getAs(null, "/api/public/experiences").andExpect(jsonPath("$.data", hasSize(0)));
		getAs(null, "/api/public/experiences/" + id).andExpect(status().isNotFound());

		// Certified by an admin and switched available by the guide: the experience appears.
		String pendingGuideId = guides.findByUserId(pending.getId()).orElseThrow().getId();
		putAs(user(Role.ADMIN), "/api/admin/guides/" + pendingGuideId, """
				{"account":%s,"profile":{"city":"Fès","languages":["fr"]},"certificationStatus":"CERTIFIED"}"""
			.formatted(identity("Pending"))).andExpect(status().isOk());
		getAs(null, "/api/public/experiences").andExpect(jsonPath("$.data", hasSize(0)));
		putAs(pending, "/api/guide/me", "{\"city\":\"Fès\",\"languages\":[\"fr\"],\"available\":true}")
			.andExpect(status().isOk());
		getAs(null, "/api/public/experiences").andExpect(jsonPath("$.data", hasSize(1)));
		getAs(pending, "/api/guide/experiences/" + id).andExpect(jsonPath("$.data.onMarketplace").value(true));
	}

	@Test
	void theGuidesListingHidesAndShowsTheirExperiences() throws Exception {
		String id = published("Live", "CULTURAL", "Marrakech", 1000);
		User admin = user(Role.ADMIN);

		postAs(admin, "/api/admin/guides/" + guideId + "/suspend", null).andExpect(status().isOk());
		getAs(null, "/api/public/experiences").andExpect(jsonPath("$.data", hasSize(0)));
		getAs(null, "/api/public/experiences/" + id).andExpect(status().isNotFound());
		getAs(null, "/api/public/guides/" + guideId + "/experiences").andExpect(status().isNotFound());
		postAs(admin, "/api/admin/guides/" + guideId + "/reactivate", null).andExpect(status().isOk());
		getAs(null, "/api/public/experiences").andExpect(jsonPath("$.data", hasSize(1)));

		// The guide's own switch.
		putAs(guide, "/api/guide/me", "{\"city\":\"Marrakech\",\"languages\":[\"fr\"],\"available\":false}")
			.andExpect(status().isOk());
		getAs(null, "/api/public/experiences").andExpect(jsonPath("$.data", hasSize(0)));
		putAs(guide, "/api/guide/me", "{\"city\":\"Marrakech\",\"languages\":[\"fr\"],\"available\":true}")
			.andExpect(status().isOk());
		getAs(null, "/api/public/experiences").andExpect(jsonPath("$.data", hasSize(1)));

		// Closing the account hides them for good; the records stay.
		deleteAs(admin, "/api/admin/guides/" + guideId).andExpect(status().isOk());
		getAs(null, "/api/public/experiences").andExpect(jsonPath("$.data", hasSize(0)));
		assertThat(experiences.findById(id).orElseThrow().isGuideListed()).isFalse();
		assertThat(experiences.findById(id).orElseThrow().getVersion()).isGreaterThan(1L);
	}

	@Test
	void filtersAndSorts() throws Exception {
		String walk = published("Medina walk", "CULTURAL", "Marrakech", 30_000);
		String cooking = published("Cooking class", "CULINARY", "Marrakech", 55_000);
		User other = anotherGuide(true);
		String fes = published(other, experience("Fès el-Bali", "HISTORICAL", "Fès", 35_000)
			.replace("[\"fr\",\"en\"]", "[\"es\"]"));

		getAs(null, "/api/public/experiences?city=FES").andExpect(jsonPath("$.data[*].id", contains(fes)));
		getAs(null, "/api/public/experiences?city=fès").andExpect(jsonPath("$.data[*].id", contains(fes)));
		getAs(null, "/api/public/experiences?city=Fe").andExpect(jsonPath("$.data", hasSize(0)));
		getAs(null, "/api/public/experiences?category=CULINARY").andExpect(jsonPath("$.data[*].id", contains(cooking)));
		getAs(null, "/api/public/experiences?language=es").andExpect(jsonPath("$.data[*].id", contains(fes)));
		getAs(null, "/api/public/experiences?minPrice=31000&maxPrice=55000&sort=price_asc")
			.andExpect(jsonPath("$.data[*].id", contains(fes, cooking)));
		getAs(null, "/api/public/experiences?sort=price_desc").andExpect(jsonPath("$.data[*].id", contains(cooking, fes, walk)));
		getAs(null, "/api/public/experiences").andExpect(jsonPath("$.data[*].id", contains(fes, cooking, walk)));
		getAs(null, "/api/public/experiences?q=cooking").andExpect(jsonPath("$.data[*].id", contains(cooking)));
		getAs(null, "/api/public/experiences?q=souks").andExpect(jsonPath("$.data", hasSize(3)));
		getAs(null, "/api/public/experiences?sort=cheapest").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.sort").exists());
		getAs(null, "/api/public/experiences?limit=2").andExpect(jsonPath("$.meta.pages").value(2));
	}

	@Test
	void anExperienceHasNoRatingOfItsOwn() throws Exception {
		String id = published("Medina walk", "CULTURAL", "Marrakech", 30_000);
		getAs(null, "/api/public/experiences").andExpect(jsonPath("$.data[0].ratingAverage").doesNotExist())
			.andExpect(jsonPath("$.data[0].guide.ratingAverage").value(0.0));
		getAs(null, "/api/public/experiences/" + id).andExpect(jsonPath("$.data.ratingAverage").doesNotExist())
			.andExpect(jsonPath("$.data.guide.ratingCount").value(0));
		getAs(guide, "/api/guide/experiences/" + id).andExpect(jsonPath("$.data.ratingAverage").doesNotExist());
		getAs(null, "/api/public/experiences?sort=rating").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.sort").exists());
	}

	@Test
	void theFilterChoicesAreWhatVisitorsCanFind() throws Exception {
		getAs(null, "/api/public/experiences/filters").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.cities", hasSize(0)))
			.andExpect(jsonPath("$.data.languages", hasSize(0)))
			.andExpect(jsonPath("$.data.categories", hasSize(0)));

		published("Medina walk", "CULTURAL", "Marrakech", 30_000);
		published("Cooking class", "CULINARY", "Marrakech", 55_000);
		published("Tanneries", "CULTURAL", "Fès", 20_000);
		published("Mellah", "CULTURAL", "Fès", 20_000);
		published("Bou Inania", "CULTURAL", "FES", 20_000);
		// Not on the marketplace: a draft, a hidden one, one of a guide who is not certified.
		create(guide, experience("Draft", "NATURE", "Ifrane", 1000));
		String hidden = published("Hidden", "WELLNESS", "Agadir", 1000);
		postAs(user(Role.ADMIN), "/api/admin/experiences/" + hidden + "/hide", "{\"reason\":\"Copied photos\"}")
			.andExpect(status().isOk());
		published(anotherGuide(false), experience("Unlisted", "ADVENTURE", "Merzouga", 1000));

		getAs(null, "/api/public/experiences/filters")
			.andExpect(jsonPath("$.data.cities[*].value", contains("Fès", "Marrakech")))
			.andExpect(jsonPath("$.data.cities[*].count", contains(3, 2)))
			.andExpect(jsonPath("$.data.languages[*].value", contains("en", "fr")))
			.andExpect(jsonPath("$.data.languages[*].count", contains(5, 5)))
			.andExpect(jsonPath("$.data.categories[*].value", contains("CULINARY", "CULTURAL")))
			.andExpect(jsonPath("$.data.categories[*].count", contains(1, 4)));
		getAs(null, "/api/public/experiences?city=Fès").andExpect(jsonPath("$.meta.total").value(3));
	}

	@Test
	void aGuidesPublicList() throws Exception {
		String mine = published("Mine", "CULTURAL", "Marrakech", 1000);
		User other = anotherGuide(true);
		published(other, experience("Theirs", "CULTURAL", "Fès", 1000));
		getAs(null, "/api/public/guides/" + guideId + "/experiences").andExpect(status().isOk())
			.andExpect(jsonPath("$.meta.total").value(1))
			.andExpect(jsonPath("$.data[0].id").value(mine));
		getAs(null, "/api/public/guides/nope/experiences").andExpect(status().isNotFound());
	}

	@Test
	void theIndexesExist() {
		List<Document> indexes = mongo.getCollection(Collections.EXPERIENCES).listIndexes().into(new ArrayList<>());
		assertThat(indexes.stream().map(d -> d.getString("name"))).contains("guide_own", "public_newest", "public_city",
				"public_category", "text_title_description");
		Document text = indexes.stream().filter(d -> "text_title_description".equals(d.getString("name"))).findFirst()
			.orElseThrow();
		assertThat(text.getString("default_language")).isEqualTo("none");
	}
}
