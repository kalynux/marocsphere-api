package ma.marocsphere.modules.stats;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.seed.SeedRunner;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.support.ApiTest;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

/** {@code GET /api/admin/stats} (3.10, inventory #2), on the seed data. */
class StatsApiTests extends ApiTest {

	@Autowired
	SeedRunner seed;

	long count(String collection, Document filter) {
		return mongo.getCollection(collection).countDocuments(filter);
	}

	@Test
	void countsTheSeed() throws Exception {
		assertThat(seed.run(false, "seed-password-for-tests").ok()).isTrue();
		ResultActions r = getAs(users.findByEmail("data@marocsphere.test").orElseThrow(), "/api/admin/stats")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.generatedAt").exists());

		List<String> roles = read(r, "$.data.accounts[*].role");
		assertThat(roles).doesNotContain("DEVELOPER").contains("CLIENT", "SUPER_ADMIN", "ADMIN_DATA");
		r.andExpect(jsonPath("$.data.accounts[?(@.role=='CLIENT')].total").value(2))
			.andExpect(jsonPath("$.data.accounts[?(@.role=='CLIENT')].enabled").value(2))
			.andExpect(jsonPath("$.data.accounts[?(@.role=='CLIENT')].suspended").value(0))
			.andExpect(jsonPath("$.data.accounts[?(@.role=='CLIENT')].newLast30Days").value(2))
			.andExpect(jsonPath("$.data.accounts[?(@.role=='ARTISAN')].total").value(3))
			.andExpect(jsonPath("$.data.accounts[?(@.role=='SUPER_ADMIN')].total").value(1));

		Document products = new Document("status", "PUBLISHED").append("artisanEnabled", true).append("deletedAt", null);
		Document experiences = new Document("status", "PUBLISHED").append("guideListed", true).append("deletedAt", null);
		r.andExpect(jsonPath("$.data.marketplace.productsPublished").value((int) count(Collections.PRODUCTS, products)))
			.andExpect(jsonPath("$.data.marketplace.experiencesPublished").value((int) count(Collections.EXPERIENCES, experiences)))
			.andExpect(jsonPath("$.data.marketplace.artisansListed")
				.value((int) count(Collections.ARTISANS, new Document("accountEnabled", true))))
			.andExpect(jsonPath("$.data.marketplace.guidesCertified")
				.value((int) count(Collections.GUIDES, new Document("certificationStatus", "CERTIFIED"))))
			.andExpect(jsonPath("$.data.marketplace.landmarks").value(10))
			.andExpect(jsonPath("$.data.marketplace.cooperatives").value(3));

		r.andExpect(jsonPath("$.data.bookings.total").value((int) count(Collections.RESERVATIONS, new Document())))
			.andExpect(jsonPath("$.data.bookings.byStatus.PENDING_PAYMENT").isNumber())
			.andExpect(jsonPath("$.data.bookings.byStatus.CANCELLED").isNumber())
			.andExpect(jsonPath("$.data.bookings.byStatus.NO_SHOW").isNumber());

		r.andExpect(jsonPath("$.data.breakdowns.guideLanguages[0].key").value("ar"))
			.andExpect(jsonPath("$.data.breakdowns.guideLanguages[0].count").value(2))
			.andExpect(jsonPath("$.data.breakdowns.clientNationalities[?(@.key=='FR')].count").value(1))
			.andExpect(jsonPath("$.data.breakdowns.clientNationalities[?(@.key=='GB')].count").value(1))
			.andExpect(jsonPath("$.data.breakdowns.artisanCrafts[*].key").value(contains("LEATHERWORK", "POTTERY", "WEAVING")));
	}

	@Test
	void closedAccountsAreLeftOutAndSuspendedCounted() throws Exception {
		User admin = user(Role.ADMIN);
		user(Role.CLIENT);
		setStatus(user(Role.CLIENT), "SUSPENDED");
		setStatus(user(Role.CLIENT), "CLOSED");
		getAs(admin, "/api/admin/stats").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.accounts[?(@.role=='CLIENT')].total").value(2))
			.andExpect(jsonPath("$.data.accounts[?(@.role=='CLIENT')].enabled").value(1))
			.andExpect(jsonPath("$.data.accounts[?(@.role=='CLIENT')].suspended").value(1))
			.andExpect(jsonPath("$.data.accounts[?(@.role=='GUIDE')].total").value(0))
			.andExpect(jsonPath("$.data.bookings.total").value(0))
			.andExpect(jsonPath("$.data.bookings.byStatus.COMPLETED").value(0))
			.andExpect(jsonPath("$.data.breakdowns.productCategories").isEmpty());
	}

	void setStatus(User user, String status) {
		mongo.getCollection(Collections.USERS).updateOne(new Document("_id", new ObjectId(user.getId())),
				new Document("$set", new Document("status", status)));
	}

	@Test
	void needsStatsView() throws Exception {
		getAs(user(Role.SUPPORT), "/api/admin/stats").andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.details.permission").value("STATS_VIEW"));
		getAs(user(Role.GUIDE), "/api/admin/stats").andExpect(status().isForbidden());
		getAs(null, "/api/admin/stats").andExpect(status().isUnauthorized());
	}
}
