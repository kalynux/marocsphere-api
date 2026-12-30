package ma.marocsphere.modules.sitemap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.common.PublicationStatus;
import ma.marocsphere.modules.artisans.models.Artisan;
import ma.marocsphere.modules.artisans.models.Craft;
import ma.marocsphere.modules.bookings.BookingApiTest;
import ma.marocsphere.modules.catalog.models.Product;
import ma.marocsphere.modules.experiences.models.Experience;
import ma.marocsphere.modules.guides.models.CertificationStatus;
import ma.marocsphere.modules.guides.models.Guide;
import ma.marocsphere.modules.guides.models.PrivateTour;
import ma.marocsphere.modules.users.models.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** The pages search engines should know, given to the landing site (launch plan P4.4, D-96). */
class SitemapTests extends BookingApiTest {

	User admin;

	String artisanId;

	@BeforeEach
	void staffAndTheArtisansPage() {
		admin = user(Role.ADMIN);
		artisanId = artisans.findByUserId(artisan.getId()).orElseThrow().getId();
	}

	List<String> ids(String type) throws Exception {
		return read(getAs(null, "/api/public/sitemap/" + type).andExpect(status().isOk()), "$.data[*].id");
	}

	void staff(String path, String json) throws Exception {
		postAs(admin, "/api/admin/" + path, json).andExpect(status().isOk());
	}

	String published(String ofArtisan) {
		Product p = new Product(ofArtisan);
		p.setName("Bowl");
		p.setStatus(PublicationStatus.PUBLISHED);
		return products.save(p).getId();
	}

	String publishedExperience(String ofGuide) {
		Experience e = new Experience(ofGuide, true);
		e.setTitle("Tanneries");
		e.setStatus(PublicationStatus.PUBLISHED);
		return experiences.save(e).getId();
	}

	/** A certified, available guide without anything to book. */
	Guide listedGuide() {
		Guide g = new Guide(user(Role.GUIDE).getId(), "Fès", List.of("ar"));
		g.setCertificationStatus(CertificationStatus.CERTIFIED);
		g.setAvailable(true);
		return guides.save(g);
	}

	@Test
	void aCooperativeIsListedWhileItsPageIsOnTheSite() throws Exception {
		String id = read(postAs(admin, "/api/admin/cooperatives", "{\"name\":\"Al Amal\",\"city\":\"Fès\"}")
			.andExpect(status().isCreated()), "$.data.id");
		assertThat(ids("COOPERATIVE")).isEmpty();
		putAs(admin, "/api/admin/cooperatives/" + id + "/page", "{\"story\":{\"fr\":\"a\",\"en\":\"a\",\"ar\":\"a\"}}")
			.andExpect(status().isOk());
		putAs(admin, "/api/admin/cooperatives/" + id + "/publication", null).andExpect(status().isOk());
		assertThat(ids("COOPERATIVE")).containsExactly(id);
	}

	// ── Products and experiences ─────────────────────────────────────────────

	@Test
	void aProductOnTheMarketplaceIsListedWithItsLastChangeAndNothingElse() throws Exception {
		List<Map<String, Object>> items = read(getAs(null, "/api/public/sitemap/PRODUCT").andExpect(status().isOk())
			.andExpect(jsonPath("$.meta.total").value(1))
			.andExpect(jsonPath("$.meta.limit").value(1000))
			.andExpect(jsonPath("$.data[*].id", contains(productId))), "$.data");

		assertThat(items.getFirst()).containsOnlyKeys("id", "updatedAt")
			.containsEntry("updatedAt", products.findById(productId).orElseThrow().getUpdatedAt().toString());
	}

	@Test
	void whatStaffHideLeavesAndReturnsWhenShownAgain() throws Exception {
		staff("products/" + productId + "/hide", "{\"reason\":\"Wrong photos\"}");
		staff("experiences/" + experienceId + "/hide", "{\"reason\":\"Wrong photos\"}");
		assertThat(ids("PRODUCT")).isEmpty();
		assertThat(ids("EXPERIENCE")).isEmpty();

		staff("products/" + productId + "/unhide", null);
		staff("experiences/" + experienceId + "/unhide", null);
		assertThat(ids("PRODUCT")).containsExactly(productId);
		assertThat(ids("EXPERIENCE")).containsExactly(experienceId);
	}

	@Test
	void whatItsOwnerUnpublishesOrDeletesLeaves() throws Exception {
		String bowl = published(artisanId);
		postAs(artisan, "/api/artisan/products/" + productId + "/unpublish", null).andExpect(status().isOk());
		assertThat(ids("PRODUCT")).containsExactly(bowl);
		deleteAs(artisan, "/api/artisan/products/" + bowl).andExpect(status().isOk());
		assertThat(ids("PRODUCT")).isEmpty();

		String tanneries = publishedExperience(guideId);
		postAs(guide, "/api/guide/experiences/" + experienceId + "/unpublish", null).andExpect(status().isOk());
		assertThat(ids("EXPERIENCE")).containsExactly(tanneries);
		deleteAs(guide, "/api/guide/experiences/" + tanneries).andExpect(status().isOk());
		assertThat(ids("EXPERIENCE")).isEmpty();
	}

	@Test
	void anEditedProductCarriesItsNewDate() throws Exception {
		Instant before = lastChangeOfTheProduct();
		putAs(artisan, "/api/artisan/products/" + productId, """
				{"name":"Bowl workshop","description":"Two hours","category":"POTTERY_CERAMICS","sale":null,"workshop":
				 {"enabled":true,"pricePerPerson":25000,"durationMinutes":120,"maxParticipants":4,"meetingAddress":
				  {"fullName":"Atelier","phone":"+212600000000","line1":"Derb 1","city":"Safi","countryCode":"MA"}}}""")
			.andExpect(status().isOk());
		assertThat(lastChangeOfTheProduct()).isAfter(before);
	}

	Instant lastChangeOfTheProduct() throws Exception {
		return Instant.parse(read(getAs(null, "/api/public/sitemap/PRODUCT"), "$.data[0].updatedAt"));
	}

	// ── Artisans and guides ──────────────────────────────────────────────────

	@Test
	void anArtisanIsListedOnceTheyHaveAProductOnTheMarketplace() throws Exception {
		String potter = artisans.save(new Artisan(user(Role.ARTISAN).getId(), Craft.POTTERY, "Fès", null, false)).getId();
		assertThat(ids("ARTISAN")).containsExactly(artisanId);

		published(potter);
		published(potter);
		assertThat(ids("ARTISAN")).containsExactly(artisanId, potter);

		staff("products/" + productId + "/hide", "{\"reason\":\"Wrong photos\"}");
		assertThat(ids("ARTISAN")).containsExactly(potter);
	}

	@Test
	void aGuideIsListedOnceTheyHaveAnExperienceOrAPrivateTour() throws Exception {
		Guide withTour = listedGuide();
		Guide withExperience = listedGuide();
		assertThat(ids("GUIDE")).containsExactly(guideId);

		withTour.setPrivateTour(new PrivateTour(true, 15_000L, "MAD", 2, 8, 24));
		guides.save(withTour);
		publishedExperience(withExperience.getId());
		assertThat(ids("GUIDE")).containsExactly(guideId, withTour.getId(), withExperience.getId());

		withTour = guides.findById(withTour.getId()).orElseThrow();
		withTour.setPrivateTour(PrivateTour.disabled());
		guides.save(withTour);
		assertThat(ids("GUIDE")).containsExactly(guideId, withExperience.getId());
	}

	@Test
	void aGuideNotShownToVisitorsLeavesWithTheirExperiences() throws Exception {
		available(false);
		assertNothingOfTheGuide();
		available(true);
		assertThat(ids("GUIDE")).containsExactly(guideId);
		assertThat(ids("EXPERIENCE")).containsExactly(experienceId);

		staff("guides/" + guideId + "/suspend", null);
		assertNothingOfTheGuide();
		staff("guides/" + guideId + "/reactivate", null);
		assertThat(ids("GUIDE")).containsExactly(guideId);
		assertThat(ids("EXPERIENCE")).containsExactly(experienceId);

		putAs(admin, "/api/admin/guides/" + guideId, """
				{"account":%s,"profile":{"city":"Marrakech","languages":["fr"]},"certificationStatus":"PENDING"}"""
			.formatted(identity("Amina"))).andExpect(status().isOk());
		assertNothingOfTheGuide();
	}

	void available(boolean yes) throws Exception {
		putAs(guide, "/api/guide/me", "{\"city\":\"Marrakech\",\"languages\":[\"fr\"],\"available\":" + yes + "}")
			.andExpect(status().isOk());
	}

	void assertNothingOfTheGuide() throws Exception {
		assertThat(ids("GUIDE")).isEmpty();
		assertThat(ids("EXPERIENCE")).isEmpty();
	}

	@Test
	void anArtisanSuspendedOrClosedLeavesWithTheirProducts() throws Exception {
		staff("artisans/" + artisanId + "/suspend", null);
		assertThat(ids("ARTISAN")).isEmpty();
		assertThat(ids("PRODUCT")).isEmpty();

		staff("artisans/" + artisanId + "/reactivate", null);
		assertThat(ids("ARTISAN")).containsExactly(artisanId);
		assertThat(ids("PRODUCT")).containsExactly(productId);

		deleteAs(admin, "/api/admin/artisans/" + artisanId).andExpect(status().isOk());
		assertThat(ids("ARTISAN")).isEmpty();
		assertThat(ids("PRODUCT")).isEmpty();
	}

	// ── Landmarks ────────────────────────────────────────────────────────────

	@Test
	void everyLandmarkIsListed() throws Exception {
		String id = read(postAs(admin, "/api/admin/landmarks", """
				{"name":"Jemaa el-Fna","category":"SQUARE","zone":"Marrakech","latitude":31.6258,"longitude":-7.9891,
				 "entryFee":0,"unesco":true}""").andExpect(status().isCreated()), "$.data.id");
		assertThat(ids("LANDMARK")).containsExactly(id);

		deleteAs(admin, "/api/admin/landmarks/" + id).andExpect(status().isOk());
		assertThat(ids("LANDMARK")).isEmpty();
	}

	// ── Paging ───────────────────────────────────────────────────────────────

	@Test
	void thePagesFollowEachOtherWithoutAGapWhateverChangesMeanwhile() throws Exception {
		String second = published(artisanId);
		String third = published(artisanId);
		getAs(null, "/api/public/sitemap/PRODUCT?limit=2").andExpect(status().isOk())
			.andExpect(jsonPath("$.data[*].id", contains(productId, second)))
			.andExpect(jsonPath("$.meta.total").value(3))
			.andExpect(jsonPath("$.meta.pages").value(2));

		// A change to the first one does not move it.
		staff("products/" + productId + "/hide", "{\"reason\":\"Wrong photos\"}");
		staff("products/" + productId + "/unhide", null);
		getAs(null, "/api/public/sitemap/PRODUCT?limit=2&page=2").andExpect(status().isOk())
			.andExpect(jsonPath("$.data[*].id", contains(third)));
		getAs(null, "/api/public/sitemap/PRODUCT?limit=1000&page=1000000").andExpect(status().isOk())
			.andExpect(jsonPath("$.data").isEmpty())
			.andExpect(jsonPath("$.meta.total").value(3));
	}

	@Test
	void wrongParametersAreRefused() throws Exception {
		getAs(null, "/api/public/sitemap/PRODUCT?limit=1001").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"))
			.andExpect(jsonPath("$.error.details.fields.limit").exists());
		getAs(null, "/api/public/sitemap/PRODUCT?page=0").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.page").exists());
		getAs(null, "/api/public/sitemap/PRODUCT?page=abc").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"))
			.andExpect(jsonPath("$.error.details.fields.page").exists());
		getAs(null, "/api/public/sitemap/COOPERATIVE").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("REQUEST_MALFORMED"));
	}
}
