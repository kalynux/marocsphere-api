package ma.marocsphere.modules.reviews;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.database.Collections;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.services.UserService;
import ma.marocsphere.support.ApiTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Reviews of MarocSphere itself (3.6): written by users, shown once an admin approves them. */
class PlatformReviewTests extends ApiTest {

	@Autowired
	UserService userService;

	static final String PATH = "/api/account/platform-review";

	@Test
	void aReviewIsShownOnceApprovedAndGoesBackToModerationWhenEdited() throws Exception {
		User client = user(Role.CLIENT);
		User admin = user(Role.ADMIN);
		getAs(client, PATH).andExpect(status().isOk()).andExpect(jsonPath("$.data").value(nullValue()));

		String id = read(postAs(client, PATH, "{\"rating\":5,\"comment\":\"Super site\"}").andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.status").value("PENDING")), "$.data.id");
		getAs(null, "/api/public/platform-reviews").andExpect(jsonPath("$.data", hasSize(0)));

		postAs(admin, "/api/admin/platform-reviews/" + id + "/approve", null).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.status").value("APPROVED"))
			.andExpect(jsonPath("$.data.moderatedBy").value(admin.getId()));
		getAs(null, "/api/public/platform-reviews").andExpect(status().isOk())
			.andExpect(jsonPath("$.data", hasSize(1)))
			.andExpect(jsonPath("$.data[0].authorName").value("Test C."))
			.andExpect(jsonPath("$.data[0].role").value("CLIENT"))
			.andExpect(jsonPath("$.data[0].rating").value(5));

		postAs(client, PATH, "{\"rating\":3,\"comment\":\"Moins bien\"}").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.id").value(id))
			.andExpect(jsonPath("$.data.status").value("PENDING"));
		getAs(null, "/api/public/platform-reviews").andExpect(jsonPath("$.data", hasSize(0)));

		postAs(admin, "/api/admin/platform-reviews/" + id + "/reject", "{\"reason\":\"Pas assez détaillé\"}")
			.andExpect(status().isOk());
		getAs(client, PATH).andExpect(jsonPath("$.data.status").value("REJECTED"))
			.andExpect(jsonPath("$.data.rejectionReason").value("Pas assez détaillé"));
		getAs(admin, "/api/admin/platform-reviews?status=REJECTED").andExpect(jsonPath("$.data", hasSize(1)))
			.andExpect(jsonPath("$.data[0].email").value(client.getEmail()));
		getAs(admin, "/api/admin/platform-reviews?status=APPROVED").andExpect(jsonPath("$.data", hasSize(0)));

		deleteAs(client, PATH).andExpect(status().isOk());
		deleteAs(client, PATH).andExpect(status().isNotFound());
	}

	@Test
	void onlyClientsArtisansAndGuidesWriteAndOnlyAdminsModerate() throws Exception {
		postAs(user(Role.ADMIN), PATH, "{\"rating\":5,\"comment\":\"Mine\"}").andExpect(status().isForbidden());
		postAs(user(Role.GUIDE), PATH, "{\"rating\":0,\"comment\":\"\"}").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.rating").exists())
			.andExpect(jsonPath("$.error.details.fields.comment").exists());
		String id = read(postAs(user(Role.ARTISAN), PATH, "{\"rating\":4,\"comment\":\"Bien\"}")
			.andExpect(status().isCreated()), "$.data.id");

		User data = user(Role.ADMIN_DATA);
		getAs(data, "/api/admin/platform-reviews").andExpect(status().isForbidden());
		postAs(data, "/api/admin/platform-reviews/" + id + "/approve", null).andExpect(status().isForbidden());
		deleteAs(user(Role.ADMIN), "/api/admin/platform-reviews/" + id).andExpect(status().isOk());
		assertThat(mongo.getCollection(Collections.PLATFORM_REVIEWS).countDocuments()).isZero();
	}

	@Test
	void closingTheAccountDeletesItsReview() throws Exception {
		User client = user(Role.CLIENT);
		postAs(client, PATH, "{\"rating\":5,\"comment\":\"Bye\"}").andExpect(status().isCreated());
		userService.closeAndAnonymise(client.getId());
		assertThat(mongo.getCollection(Collections.PLATFORM_REVIEWS).countDocuments()).isZero();
	}
}
