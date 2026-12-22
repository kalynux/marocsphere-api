package ma.marocsphere.modules.notifications;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.modules.bookings.BookingApiTest;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.services.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

/** Notifications written when bookings and reviews move (3.6), and their owner's endpoints. */
class NotificationTests extends BookingApiTest {

	static final String PATH = "/api/account/notifications";

	@Autowired
	UserService userService;

	ResultActions inbox(User as) throws Exception {
		return getAs(as, PATH).andExpect(status().isOk());
	}

	List<String> kinds(User as) throws Exception {
		return read(inbox(as), "$.data[*].kind");
	}

	@Test
	void eachSideHearsWhatConcernsThem() throws Exception {
		String id = bookAndPay(client, "WORKSHOP", productId, at("09:00"), 2, null);
		assertThat(kinds(client)).isEmpty();
		inbox(artisan).andExpect(jsonPath("$.data", hasSize(1)))
			.andExpect(jsonPath("$.data[0].kind").value("PROVIDER_BOOKING_TO_ANSWER"))
			.andExpect(jsonPath("$.data[0].category").value("RESERVATION"))
			.andExpect(jsonPath("$.data[0].title").value("Nouvelle réservation à confirmer"))
			.andExpect(jsonPath("$.data[0].data.reference").value(reservation(id).getReference()))
			.andExpect(jsonPath("$.data[0].data.title").value("Tajine workshop"))
			.andExpect(jsonPath("$.data[0].data.startAt").value(at("09:00")))
			.andExpect(jsonPath("$.data[0].data.participants").value(2))
			.andExpect(jsonPath("$.data[0].data.confirmBy").exists())
			.andExpect(jsonPath("$.data[0].refType").value("RESERVATION"))
			.andExpect(jsonPath("$.data[0].refId").value(id))
			.andExpect(jsonPath("$.data[0].read").value(false));

		postAs(artisan, "/api/artisan/reservations/" + id + "/accept", null).andExpect(status().isOk());
		assertThat(kinds(client)).containsExactly("CLIENT_BOOKING_CONFIRMED");

		postAs(client, "/api/client/reservations/" + id + "/cancel", "{\"reason\":\"Ill\"}").andExpect(status().isOk());
		inbox(artisan).andExpect(jsonPath("$.data[0].kind").value("PROVIDER_BOOKING_CANCELLED"))
			.andExpect(jsonPath("$.data[0].data.cancelledBy").value("CLIENT"))
			.andExpect(jsonPath("$.data[0].data.refundAmount").value(40_000))
			.andExpect(jsonPath("$.data[0].data.currency").value("MAD"));
		assertThat(kinds(client)).containsExactly("CLIENT_BOOKING_CONFIRMED");
	}

	@Test
	void rejectedExpiredAndProviderCancelledBookingsTellTheClient() throws Exception {
		String rejected = bookAndPay(client, "WORKSHOP", productId, at("09:00"), 1, null);
		postAs(artisan, "/api/artisan/reservations/" + rejected + "/reject", "{\"reason\":\"Kiln broken\"}")
			.andExpect(status().isOk());
		inbox(client).andExpect(jsonPath("$.data[0].kind").value("CLIENT_BOOKING_REJECTED"))
			.andExpect(jsonPath("$.data[0].data.reason").value("Kiln broken"))
			.andExpect(jsonPath("$.data[0].message", startsWith("Votre réservation " + reservation(rejected).getReference())));

		String expiring = bookAndPay(client, "WORKSHOP", productId, at("13:00"), 1, null);
		assertThat(reservations.expireUnconfirmed(reservation(expiring).getConfirmBy().plusSeconds(1))).isEqualTo(1);
		assertThat(kinds(client)).first().isEqualTo("CLIENT_BOOKING_EXPIRED");
		assertThat(kinds(artisan)).first().isEqualTo("PROVIDER_BOOKING_EXPIRED");

		String cancelled = bookAndPay(client, "WORKSHOP", productId, at("15:00"), 1, null);
		postAs(artisan, "/api/artisan/reservations/" + cancelled + "/accept", null).andExpect(status().isOk());
		int artisanBefore = kinds(artisan).size();
		postAs(artisan, "/api/artisan/reservations/" + cancelled + "/cancel", "{\"reason\":\"Sick\"}")
			.andExpect(status().isOk());
		inbox(client).andExpect(jsonPath("$.data[0].kind").value("CLIENT_BOOKING_CANCELLED"))
			.andExpect(jsonPath("$.data[0].data.cancelledBy").value("ARTISAN"));
		assertThat(kinds(artisan)).hasSize(artisanBefore);
	}

	@Test
	void anUnpaidBookingTellsNoOne() throws Exception {
		String id = read(book(client, "WORKSHOP", productId, at("09:00"), 1, null).andExpect(status().isCreated()),
				"$.data.reservation.id");
		postAs(client, "/api/client/reservations/" + id + "/cancel", null).andExpect(status().isOk());
		assertThat(mongo.getCollection(Collections.NOTIFICATIONS).countDocuments()).isZero();
	}

	@Test
	void aCompletedBookingInvitesAReviewAndTheFirstReviewTellsTheProvider() throws Exception {
		String id = bookAndPay(client, "EXPERIENCE", experienceId, at("09:00"), 1, null);
		postAs(guide, "/api/guide/reservations/" + id + "/accept", null).andExpect(status().isOk());
		Instant end = Instant.now().minusSeconds(60);
		shift(id, end.minus(3, ChronoUnit.HOURS), end);
		postAs(guide, "/api/guide/reservations/" + id + "/complete", null).andExpect(status().isOk());
		inbox(client).andExpect(jsonPath("$.data[0].kind").value("CLIENT_BOOKING_COMPLETED"))
			.andExpect(jsonPath("$.data[0].data.providerType").value("GUIDE"))
			.andExpect(jsonPath("$.data[0].data.providerId").value(guideId));

		String review = "{\"targetType\":\"GUIDE\",\"targetId\":\"%s\",\"rating\":%d}";
		postAs(client, "/api/client/reviews", review.formatted(guideId, 4)).andExpect(status().isCreated());
		inbox(guide).andExpect(jsonPath("$.data[0].kind").value("PROVIDER_REVIEW_RECEIVED"))
			.andExpect(jsonPath("$.data[0].category").value("REVIEW"))
			.andExpect(jsonPath("$.data[0].data.rating").value(4));
		int before = kinds(guide).size();
		postAs(client, "/api/client/reviews", review.formatted(guideId, 5)).andExpect(status().isOk());
		assertThat(kinds(guide)).hasSize(before);
	}

	@Test
	void theOwnerReadsAndClearsTheirNotifications() throws Exception {
		bookAndPay(client, "WORKSHOP", productId, at("09:00"), 1, null);
		bookAndPay(client, "WORKSHOP", productId, at("13:00"), 1, null);
		getAs(artisan, PATH + "/unread-count").andExpect(jsonPath("$.data.count").value(2));
		String first = read(inbox(artisan), "$.data[0].id");

		patchAs(client, PATH + "/" + first + "/read", null).andExpect(status().isNotFound());
		deleteAs(client, PATH + "/" + first).andExpect(status().isNotFound());
		patchAs(artisan, PATH + "/" + first + "/read", null).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.read").value(true))
			.andExpect(jsonPath("$.data.readAt").exists());
		getAs(artisan, PATH + "/unread-count").andExpect(jsonPath("$.data.count").value(1));
		getAs(artisan, PATH + "?unread=true").andExpect(jsonPath("$.data", hasSize(1)));

		patchAs(artisan, PATH + "/read-all", null).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.updated").value(1));
		getAs(artisan, PATH + "/unread-count").andExpect(jsonPath("$.data.count").value(0));

		deleteAs(artisan, PATH + "/" + first).andExpect(status().isOk());
		inbox(artisan).andExpect(jsonPath("$.data", hasSize(1)));
		getAs(null, PATH).andExpect(status().isUnauthorized());

		userService.closeAndAnonymise(artisan.getId());
		assertThat(mongo.getCollection(Collections.NOTIFICATIONS).countDocuments()).isZero();
	}
}
