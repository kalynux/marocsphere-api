package ma.marocsphere.modules.stats;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.common.PublicationStatus;
import ma.marocsphere.modules.artisans.models.Artisan;
import ma.marocsphere.modules.artisans.models.Craft;
import ma.marocsphere.modules.bookings.BookingApiTest;
import ma.marocsphere.modules.catalog.models.Product;
import ma.marocsphere.modules.catalog.models.ProductCategory;
import ma.marocsphere.modules.experiences.models.Experience;
import ma.marocsphere.modules.experiences.models.ExperienceCategory;
import ma.marocsphere.modules.guides.models.CertificationStatus;
import ma.marocsphere.modules.guides.models.Guide;
import ma.marocsphere.modules.users.models.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

/**
 * "Published" in {@code GET /api/admin/stats} means "visible on the marketplace" (P1.15): the
 * figures are those of the public lists, in the totals and in the breakdowns.
 */
class PublishedStatsTests extends BookingApiTest {

	User admin;

	/** The world's product and experience are the only ones on the marketplace. */
	@BeforeEach
	void oneOfEachOnTheMarketplace() {
		admin = user(Role.ADMIN);
		Product p = products.findById(productId).orElseThrow();
		p.setCategory(ProductCategory.POTTERY_CERAMICS);
		products.save(p);
		Experience e = experiences.findById(experienceId).orElseThrow();
		e.setCategory(ExperienceCategory.CULTURAL);
		experiences.save(e);
	}

	String product(String artisanId, ProductCategory category, PublicationStatus status) {
		Product p = new Product(artisanId);
		p.setName(category.name());
		p.setCategory(category);
		p.setStatus(status);
		return products.save(p).getId();
	}

	String experience(String ofGuide, ExperienceCategory category, PublicationStatus status) {
		Experience e = new Experience(ofGuide, true);
		e.setTitle(category.name());
		e.setCategory(category);
		e.setStatus(status);
		return experiences.save(e).getId();
	}

	String listedGuide(User account) {
		Guide g = new Guide(account.getId(), "Fès", List.of("ar"));
		g.setCertificationStatus(CertificationStatus.CERTIFIED);
		g.setAvailable(true);
		return guides.save(g).getId();
	}

	@Test
	void deletedDraftAndSuspendedArtisansProductsAreNotPublished() throws Exception {
		String own = artisans.findByUserId(artisan.getId()).orElseThrow().getId();
		product(own, ProductCategory.TEXTILES, PublicationStatus.DRAFT);
		String deleted = product(own, ProductCategory.JEWELRY, PublicationStatus.PUBLISHED);
		deleteAs(artisan, "/api/artisan/products/" + deleted).andExpect(status().isOk());
		String suspended = artisans.save(new Artisan(user(Role.ARTISAN).getId(), Craft.LEATHERWORK, "Fès", null, false)).getId();
		product(suspended, ProductCategory.LEATHERWORK, PublicationStatus.PUBLISHED);
		postAs(admin, "/api/admin/artisans/" + suspended + "/suspend", null).andExpect(status().isOk());

		getAs(admin, "/api/admin/stats").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.marketplace.productsPublished").value(publicTotal("products")))
			.andExpect(jsonPath("$.data.breakdowns.productCategories", hasSize(1)))
			.andExpect(jsonPath("$.data.breakdowns.productCategories[0].key").value("POTTERY_CERAMICS"))
			.andExpect(jsonPath("$.data.breakdowns.productCategories[0].count").value(1));
		assertThat(publicTotal("products")).isEqualTo(1);

		postAs(admin, "/api/admin/artisans/" + suspended + "/reactivate", null).andExpect(status().isOk());
		getAs(admin, "/api/admin/stats").andExpect(jsonPath("$.data.marketplace.productsPublished").value(2))
			.andExpect(jsonPath("$.data.breakdowns.productCategories", hasSize(2)));
	}

	@Test
	void deletedDraftAndUnlistedGuidesExperiencesAreNotPublished() throws Exception {
		experience(guideId, ExperienceCategory.NATURE, PublicationStatus.DRAFT);
		String deleted = experience(guideId, ExperienceCategory.CULINARY, PublicationStatus.PUBLISHED);
		deleteAs(guide, "/api/guide/experiences/" + deleted).andExpect(status().isOk());
		String unlisted = listedGuide(user(Role.GUIDE));
		experience(unlisted, ExperienceCategory.WELLNESS, PublicationStatus.PUBLISHED);
		postAs(admin, "/api/admin/guides/" + unlisted + "/suspend", null).andExpect(status().isOk());

		getAs(admin, "/api/admin/stats").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.marketplace.experiencesPublished").value(publicTotal("experiences")))
			.andExpect(jsonPath("$.data.breakdowns.experienceCategories", hasSize(1)))
			.andExpect(jsonPath("$.data.breakdowns.experienceCategories[0].key").value("CULTURAL"))
			.andExpect(jsonPath("$.data.breakdowns.experienceCategories[0].count").value(1));
		assertThat(publicTotal("experiences")).isEqualTo(1);
	}

	/** What a visitor's list counts. */
	int publicTotal(String list) throws Exception {
		ResultActions visitors = getAs(null, "/api/public/" + list).andExpect(status().isOk());
		return read(visitors, "$.meta.total");
	}
}
