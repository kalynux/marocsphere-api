package ma.marocsphere.modules.sitemap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.common.PublicationStatus;
import ma.marocsphere.modules.artisans.models.Artisan;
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

	/** A certified, available guide without anything to book. */
	Guide listedGuide() {
		Guide g = new Guide(user(Role.GUIDE).getId(), "Fès", List.of("ar"));
		g.setCertificationStatus(CertificationStatus.CERTIFIED);
		g.setAvailable(true);
		return guides.save(g);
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
		postAs(artisan, "/api/artisan/products/" + productId + "/unpublish", null).andExpect(status().isOk());
		assertThat(ids("PRODUCT")).isEmpty();

		deleteAs(guide, "/api/guide/experiences/" + experienceId).andExpect(status().isOk());
		assertThat(ids("EXPERIENCE")).isEmpty();
	}

	// ── Artisans and guides ──────────────────────────────────────────────────

	@Test
	void anArtisanIsListedOnceTheyHaveAProductOnTheMarketplace() throws Exception {
		String potter = artisans.save(new Artisan(user(Role.ARTISAN).getId(), "POTTERY", "Fès", null, false)).getId();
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
		Experience e = new Experience(withExperience.getId(), true);
		e.setTitle("Tanneries");
		e.setStatus(PublicationStatus.PUBLISHED);
		experiences.save(e);
		assertThat(ids("GUIDE")).containsExactly(guideId, withTour.getId(), withExperience.getId());
	}

	@Test
	void aGuideWhoIsNotListedLeavesWithTheirExperiences() throws Exception {
		staff("guides/" + guideId + "/suspend", null);
		assertThat(ids("GUIDE")).isEmpty();
		assertThat(ids("EXPERIENCE")).isEmpty();
	}

	@Test
	void aSuspendedArtisanLeavesWithTheirProducts() throws Exception {
		staff("artisans/" + artisanId + "/suspend", null);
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
		getAs(null, "/api/public/sitemap/COOPERATIVE").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("REQUEST_MALFORMED"));
	}
}
