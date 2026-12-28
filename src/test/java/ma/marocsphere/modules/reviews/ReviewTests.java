package ma.marocsphere.modules.reviews;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.modules.artisans.models.Artisan;
import ma.marocsphere.modules.artisans.services.ArtisanService;
import ma.marocsphere.modules.bookings.BookingApiTest;
import ma.marocsphere.modules.users.models.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.test.web.servlet.ResultActions;

/** Reviews of artisans and guides (3.6, D-56). */
class ReviewTests extends BookingApiTest {

	@Autowired
	ArtisanService artisanService;

	String artisanId() {
		return artisans.findByUserId(artisan.getId()).orElseThrow().getId();
	}

	/** A workshop of {@code as} at {@code time} on the test day, accepted, then over and marked completed. */
	String completedWorkshop(User as, String time) throws Exception {
		String id = bookAndPay(as, "WORKSHOP", productId, at(time), 1, null);
		postAs(artisan, "/api/artisan/reservations/" + id + "/accept", null).andExpect(status().isOk());
		Instant end = Instant.now().minusSeconds(60);
		shift(id, end.minus(2, ChronoUnit.HOURS), end);
		postAs(artisan, "/api/artisan/reservations/" + id + "/complete", null).andExpect(status().isOk());
		return id;
	}

	ResultActions review(User as, String type, String targetId, int rating, String comment) throws Exception {
		return postAs(as, "/api/client/reviews", """
				{"targetType":"%s","targetId":"%s","rating":%d,"comment":%s}"""
			.formatted(type, targetId, rating, comment == null ? "null" : "\"" + comment + "\""));
	}

	@Test
	void onlyACompletedBookingLetsAClientReview() throws Exception {
		review(client, "ARTISAN", artisanId(), 5, "Great").andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("REVIEW_NOT_ALLOWED"));

		confirmedWorkshop();
		review(client, "ARTISAN", artisanId(), 5, "Great").andExpect(status().isConflict());

		String noShow = bookAndPay(client, "WORKSHOP", productId, at("13:00"), 1, null);
		postAs(artisan, "/api/artisan/reservations/" + noShow + "/accept", null).andExpect(status().isOk());
		Instant end = Instant.now().minusSeconds(60);
		shift(noShow, end.minus(2, ChronoUnit.HOURS), end);
		postAs(artisan, "/api/artisan/reservations/" + noShow + "/no-show", null).andExpect(status().isOk());
		review(client, "ARTISAN", artisanId(), 5, "Great").andExpect(status().isConflict());

		review(client, "ARTISAN", "nope", 5, null).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.targetId").exists());
		review(client, "ARTISAN", artisanId(), 6, null).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.rating").exists());
		review(user(Role.ARTISAN), "ARTISAN", artisanId(), 5, null).andExpect(status().isForbidden());
	}

	@Test
	void oneEditableReviewPerClientAndProviderMovesTheRating() throws Exception {
		completedWorkshop(client, "09:00");
		getAs(client, "/api/client/reviews/to-write").andExpect(status().isOk())
			.andExpect(jsonPath("$.data", hasSize(1)))
			.andExpect(jsonPath("$.data[0].target.type").value("ARTISAN"))
			.andExpect(jsonPath("$.data[0].target.id").value(artisanId()))
			.andExpect(jsonPath("$.data[0].target.name").value("Test ARTISAN"));

		ResultActions first = review(client, "ARTISAN", artisanId(), 4, "  Lovely bowl  ").andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.rating").value(4))
			.andExpect(jsonPath("$.data.comment").value("Lovely bowl"))
			.andExpect(jsonPath("$.data.hidden").value(false));
		String id = read(first, "$.data.id");
		getAs(null, "/api/public/artisans/" + artisanId()).andExpect(jsonPath("$.data.ratingAverage").value(4.0))
			.andExpect(jsonPath("$.data.ratingCount").value(1));
		getAs(client, "/api/client/reviews/to-write").andExpect(jsonPath("$.data", hasSize(0)));

		review(client, "ARTISAN", artisanId(), 2, null).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.id").value(id))
			.andExpect(jsonPath("$.data.comment").doesNotExist());
		getAs(null, "/api/public/artisans/" + artisanId()).andExpect(jsonPath("$.data.ratingAverage").value(2.0))
			.andExpect(jsonPath("$.data.ratingCount").value(1));

		User other = client();
		completedWorkshop(other, "13:00");
		review(other, "ARTISAN", artisanId(), 5, "Wonderful").andExpect(status().isCreated());
		getAs(null, "/api/public/artisans/" + artisanId()).andExpect(jsonPath("$.data.ratingAverage").value(3.5))
			.andExpect(jsonPath("$.data.ratingCount").value(2));

		getAs(null, "/api/public/artisans/" + artisanId() + "/reviews?sort=rating_desc").andExpect(status().isOk())
			.andExpect(jsonPath("$.data", hasSize(2)))
			.andExpect(jsonPath("$.data[0].rating").value(5))
			.andExpect(jsonPath("$.data[0].authorName").value("Test C."))
			.andExpect(jsonPath("$.meta.total").value(2));
		getAs(artisan, "/api/artisan/reviews").andExpect(status().isOk()).andExpect(jsonPath("$.data", hasSize(2)));
		getAs(client, "/api/client/reviews").andExpect(status().isOk())
			.andExpect(jsonPath("$.data", hasSize(1)))
			.andExpect(jsonPath("$.data[0].target.name").value("Test ARTISAN"));
		getAs(null, "/api/public/artisans/" + artisanId() + "/reviews?sort=best").andExpect(status().isBadRequest());
	}

	@Test
	void theClientDeletesTheirOwnReviewOnly() throws Exception {
		completedWorkshop(client, "09:00");
		String id = read(review(client, "ARTISAN", artisanId(), 1, "Bad").andExpect(status().isCreated()), "$.data.id");

		deleteAs(client(), "/api/client/reviews/" + id).andExpect(status().isNotFound());
		deleteAs(client, "/api/client/reviews/" + id).andExpect(status().isOk());
		getAs(null, "/api/public/artisans/" + artisanId()).andExpect(jsonPath("$.data.ratingAverage").value(0.0))
			.andExpect(jsonPath("$.data.ratingCount").value(0));
		getAs(client, "/api/client/reviews/to-write").andExpect(jsonPath("$.data", hasSize(1)));
	}

	@Test
	void anAdminHidesAReviewItStopsCountingAndShowsItAgain() throws Exception {
		completedWorkshop(client, "09:00");
		String id = read(review(client, "ARTISAN", artisanId(), 1, "Spam").andExpect(status().isCreated()), "$.data.id");
		User admin = user(Role.ADMIN);
		User data = user(Role.ADMIN_DATA);

		postAs(admin, "/api/admin/reviews/" + id + "/hide", "{}").andExpect(status().isBadRequest());
		postAs(data, "/api/admin/reviews/" + id + "/hide", "{\"reason\":\"Spam\"}").andExpect(status().isForbidden());
		postAs(admin, "/api/admin/reviews/" + id + "/hide", "{\"reason\":\"Off topic\"}").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.hiddenReason").value("Off topic"))
			.andExpect(jsonPath("$.data.hiddenBy").value(admin.getId()))
			.andExpect(jsonPath("$.data.author.email").value(client.getEmail()));

		getAs(null, "/api/public/artisans/" + artisanId() + "/reviews").andExpect(jsonPath("$.data", hasSize(0)));
		getAs(null, "/api/public/artisans/" + artisanId()).andExpect(jsonPath("$.data.ratingCount").value(0));
		getAs(client, "/api/client/reviews").andExpect(jsonPath("$.data[0].hidden").value(true))
			.andExpect(jsonPath("$.data[0].hiddenReason").value("Off topic"));
		getAs(data, "/api/admin/reviews?hidden=true").andExpect(status().isOk()).andExpect(jsonPath("$.data", hasSize(1)));
		getAs(data, "/api/admin/reviews?hidden=false").andExpect(jsonPath("$.data", hasSize(0)));

		// Editing does not bring it back.
		review(client, "ARTISAN", artisanId(), 2, "Still spam").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.hidden").value(true));

		postAs(admin, "/api/admin/reviews/" + id + "/unhide", null).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.hiddenAt").doesNotExist());
		getAs(null, "/api/public/artisans/" + artisanId()).andExpect(jsonPath("$.data.ratingAverage").value(2.0))
			.andExpect(jsonPath("$.data.ratingCount").value(1));
	}

	@Test
	void aGuideIsReviewedAfterACompletedExperience() throws Exception {
		String id = bookAndPay(client, "EXPERIENCE", experienceId, at("09:00"), 2, null);
		postAs(guide, "/api/guide/reservations/" + id + "/accept", null).andExpect(status().isOk());
		Instant end = Instant.now().minusSeconds(60);
		shift(id, end.minus(3, ChronoUnit.HOURS), end);
		postAs(guide, "/api/guide/reservations/" + id + "/complete", null).andExpect(status().isOk());

		review(client, "GUIDE", guideId, 5, "Best guide").andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.target.type").value("GUIDE"));
		getAs(null, "/api/public/guides/" + guideId).andExpect(jsonPath("$.data.ratingAverage").value(5.0));
		getAs(null, "/api/public/guides/" + guideId + "/reviews").andExpect(jsonPath("$.data", hasSize(1)));
		getAs(guide, "/api/guide/reviews").andExpect(status().isOk()).andExpect(jsonPath("$.data", hasSize(1)));
		// The artisan was not booked: no review for them.
		review(client, "ARTISAN", artisanId(), 5, null).andExpect(status().isConflict());
	}

	@Test
	void myReviewOfOneArtisanOrGuideIsFoundDirectly() throws Exception {
		completedWorkshop(client, "09:00");
		String one = "/api/client/reviews?targetType=ARTISAN&targetId=" + artisanId();
		getAs(client, one).andExpect(status().isOk()).andExpect(jsonPath("$.data", hasSize(0)));
		String id = read(review(client, "ARTISAN", artisanId(), 4, "Good").andExpect(status().isCreated()), "$.data.id");

		getAs(client, one).andExpect(status().isOk())
			.andExpect(jsonPath("$.data", hasSize(1)))
			.andExpect(jsonPath("$.data[0].id").value(id))
			.andExpect(jsonPath("$.meta.total").value(1));
		getAs(client, "/api/client/reviews?targetType=GUIDE&targetId=" + guideId).andExpect(status().isOk())
			.andExpect(jsonPath("$.data", hasSize(0)));
		getAs(client(), one).andExpect(status().isOk()).andExpect(jsonPath("$.data", hasSize(0)));

		getAs(client, "/api/client/reviews?targetType=ARTISAN").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"))
			.andExpect(jsonPath("$.error.details.fields.targetId").exists());
		getAs(client, "/api/client/reviews?targetId=" + artisanId()).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.targetType").exists());
		getAs(client, "/api/client/reviews?targetType=ARTISAN&targetId=nope").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.targetId").exists());
	}

	@Test
	void aClientIsAskedToReviewMarocSphereAfterACompletedSession() throws Exception {
		String prompt = "/api/client/platform-review/prompt";
		confirmedWorkshop();
		getAs(client, prompt).andExpect(status().isOk()).andExpect(jsonPath("$.data.ask").value(false));
		completedWorkshop(client, "13:00");
		getAs(client, prompt).andExpect(status().isOk()).andExpect(jsonPath("$.data.ask").value(true));
	}

	@Test
	void aRatingUpdateIsNeverUndoneByAStaleProfileSave() {
		Artisan stale = artisans.findById(artisanId()).orElseThrow();
		artisanService.setRating(stale.getId(), 4.5, 2);
		assertThatThrownBy(() -> artisans.save(stale)).isInstanceOf(OptimisticLockingFailureException.class);
		Artisan now = artisans.findById(stale.getId()).orElseThrow();
		assertThat(now.getRatingAverage()).isEqualTo(4.5);
		assertThat(now.getRatingCount()).isEqualTo(2);
	}
}
