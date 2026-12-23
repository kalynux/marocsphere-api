package ma.marocsphere.modules.bookings;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.modules.bookings.models.ReservationStatus;
import ma.marocsphere.modules.payments.models.PaymentStatus;
import ma.marocsphere.modules.users.models.User;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

/** A booking from start to end, and who may do what to it (3.5, ADR-002 D-3, D-44). */
class BookingLifecycleTests extends BookingApiTest {

	@Test
	void bookPayAcceptThenTheDetailsAreShared() throws Exception {
		ResultActions created = book(client, "WORKSHOP", productId, at("09:00"), 2, null)
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.reservation.reference").value(matchesPattern("MS-B-[2-9A-HJKMNP-TV-Z]{6}")))
			.andExpect(jsonPath("$.data.reservation.status").value("PENDING_PAYMENT"))
			.andExpect(jsonPath("$.data.reservation.amount").value(40_000))
			.andExpect(jsonPath("$.data.reservation.unitPrice").value(20_000))
			.andExpect(jsonPath("$.data.reservation.endAt").value(at("11:00")))
			.andExpect(jsonPath("$.data.reservation.city").value("Safi"))
			.andExpect(jsonPath("$.data.reservation.meetingAddress").value(nullValue()))
			.andExpect(jsonPath("$.data.reservation.paymentDueBy").exists())
			.andExpect(jsonPath("$.data.reservation.freeCancelBy").exists())
			.andExpect(jsonPath("$.data.payment.provider").value("fake"))
			.andExpect(jsonPath("$.data.payment.status").value("REQUIRES_PAYMENT"))
			.andExpect(jsonPath("$.data.payment.clientSecret").exists());
		String id = read(created, "$.data.reservation.id");
		assertThat(slots("workshop", productId).getFirst()).containsEntry("seatsLeft", 2);
		assertThat(reservation(id).getCommissionPercent()).isEqualByComparingTo(new BigDecimal("5"));

		String secret = read(created, "$.data.payment.clientSecret");
		pay(secret, "SUCCEEDED").andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("AUTHORIZED"));
		pay(secret, "SUCCEEDED").andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("PAYMENT_NOT_PAYABLE"));
		getAs(client, "/api/client/reservations/" + id).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.status").value("AWAITING_CONFIRMATION"))
			.andExpect(jsonPath("$.data.confirmBy").exists())
			.andExpect(jsonPath("$.data.payment.clientSecret").value(nullValue()));
		Instant confirmBy = reservation(id).getConfirmBy();
		assertThat(confirmBy).isBefore(reservation(id).getStartAt().minus(2, ChronoUnit.HOURS).plusSeconds(1));
		assertThat(confirmBy).isBefore(Instant.now().plus(48, ChronoUnit.HOURS).plusSeconds(60));

		getAs(artisan, "/api/artisan/reservations?status=AWAITING_CONFIRMATION").andExpect(status().isOk())
			.andExpect(jsonPath("$.data[0].id").value(id))
			.andExpect(jsonPath("$.data[0].client.firstName").value("Test"))
			.andExpect(jsonPath("$.data[0].client.phone").value(nullValue()))
			.andExpect(jsonPath("$.data[0].message").value("Hello"));
		postAs(artisan, "/api/artisan/reservations/" + id + "/accept", null).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.status").value("CONFIRMED"))
			.andExpect(jsonPath("$.data.client.phone").value("+212611223344"));
		assertThat(paymentOf(id).getStatus()).isEqualTo(PaymentStatus.CAPTURED);
		assertThat(paymentOf(id).getAmountCaptured()).isEqualTo(40_000);
		getAs(client, "/api/client/reservations/" + id).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.meetingAddress.line1").value("12 rue des potiers"));
		postAs(artisan, "/api/artisan/reservations/" + id + "/accept", null).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("BOOKING_INVALID_STATUS"));
	}

	@Test
	void aBookingIsSeenOnlyByItsClientItsProviderAndAdmins() throws Exception {
		String id = bookAndPay(client, "EXPERIENCE", experienceId, at("09:00"), 3, null);
		getAs(client(), "/api/client/reservations/" + id).andExpect(status().isNotFound());
		getAs(artisan, "/api/artisan/reservations/" + id).andExpect(status().isNotFound());
		getAs(guide, "/api/guide/reservations/" + id).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.amount").value(90_000));
		getAs(user(Role.ADMIN_DATA), "/api/admin/reservations/" + id).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.payment.status").value("AUTHORIZED"))
			.andExpect(jsonPath("$.data.statusHistory.length()").value(2))
			.andExpect(jsonPath("$.data.statusHistory[1].byRole").value("SYSTEM"));
		getAs(client, "/api/client/reservations?offeringType=EXPERIENCE").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.length()").value(1))
			.andExpect(jsonPath("$.meta.total").value(1));
	}

	@Test
	void theProviderRejectsWithAReasonAndTheCardIsReleased() throws Exception {
		String id = bookAndPay(client, "WORKSHOP", productId, at("11:00"), 1, null);
		postAs(artisan, "/api/artisan/reservations/" + id + "/reject", "{}").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.reason").exists());
		postAs(artisan, "/api/artisan/reservations/" + id + "/reject", "{\"reason\":\"Kiln repairs that day\"}")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.status").value("REJECTED"));
		assertThat(paymentOf(id).getStatus()).isEqualTo(PaymentStatus.CANCELLED);
		getAs(client, "/api/client/reservations/" + id)
			.andExpect(jsonPath("$.data.rejectionReason").value("Kiln repairs that day"));
		assertThat(slots("workshop", productId).get(1)).containsEntry("seatsLeft", 4);
	}

	@Test
	void theClientCancelsAConfirmedBookingInTimeAndIsRefunded() throws Exception {
		String id = confirmedWorkshop();
		postAs(client, "/api/client/reservations/" + id + "/cancel", "{\"reason\":\"Change of plans\"}")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.status").value("CANCELLED"))
			.andExpect(jsonPath("$.data.cancelledBy").value("CLIENT"))
			.andExpect(jsonPath("$.data.refundAmount").value(40_000));
		assertThat(paymentOf(id).getStatus()).isEqualTo(PaymentStatus.REFUNDED);
		assertThat(paymentOf(id).getRefunds()).hasSize(1);
		postAs(client, "/api/client/reservations/" + id + "/cancel", null).andExpect(status().isConflict());
	}

	@Test
	void aLateCancellationIsNotRefunded() throws Exception {
		String id = confirmedWorkshop();
		Instant start = Instant.now().plus(10, ChronoUnit.HOURS);
		shift(id, start, start.plus(2, ChronoUnit.HOURS));
		postAs(client, "/api/client/reservations/" + id + "/cancel", null).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.status").value("CANCELLED"))
			.andExpect(jsonPath("$.data.refundAmount").value(0));
		assertThat(paymentOf(id).getStatus()).isEqualTo(PaymentStatus.CAPTURED);

		String started = confirmedWorkshop();
		shift(started, Instant.now().minusSeconds(60), Instant.now().plus(2, ChronoUnit.HOURS));
		postAs(client, "/api/client/reservations/" + started + "/cancel", null).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("BOOKING_INVALID_STATUS"));
	}

	@Test
	void cancellingBeforeTheProviderAcceptedChargesNothing() throws Exception {
		String id = bookAndPay(client, "GUIDE", guideId, at("14:00"), 2, 3);
		assertThat(reservation(id).getAmount()).isEqualTo(45_000);
		postAs(client, "/api/client/reservations/" + id + "/cancel", null).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.refundAmount").value(nullValue()));
		assertThat(paymentOf(id).getStatus()).isEqualTo(PaymentStatus.CANCELLED);
	}

	@Test
	void theProviderCancelsWithAFullRefund() throws Exception {
		String id = bookAndPay(client, "EXPERIENCE", experienceId, at("14:00"), 2, null);
		postAs(guide, "/api/guide/reservations/" + id + "/accept", null).andExpect(status().isOk());
		Instant start = Instant.now().plus(5, ChronoUnit.HOURS);
		shift(id, start, start.plus(3, ChronoUnit.HOURS));
		postAs(guide, "/api/guide/reservations/" + id + "/cancel", null).andExpect(status().isBadRequest());
		postAs(guide, "/api/guide/reservations/" + id + "/cancel", "{\"reason\":\"Sick\"}").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.cancelledBy").value("GUIDE"))
			.andExpect(jsonPath("$.data.refundAmount").value(60_000));
		assertThat(paymentOf(id).getStatus()).isEqualTo(PaymentStatus.REFUNDED);
	}

	@Test
	void afterTheSessionTheProviderClosesIt() throws Exception {
		String id = confirmedWorkshop();
		postAs(artisan, "/api/artisan/reservations/" + id + "/complete", null).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("BOOKING_INVALID_STATUS"));
		Instant end = Instant.now().minusSeconds(60);
		shift(id, end.minus(2, ChronoUnit.HOURS), end);
		postAs(artisan, "/api/artisan/reservations/" + id + "/no-show", null).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.status").value("NO_SHOW"));
		assertThat(paymentOf(id).getStatus()).isEqualTo(PaymentStatus.CAPTURED);
		postAs(artisan, "/api/artisan/reservations/" + id + "/complete", null).andExpect(status().isConflict());
	}

	@Test
	void anAdminCancelsAnyActiveBookingWithAFullRefund() throws Exception {
		String id = confirmedWorkshop();
		User dataAdmin = user(Role.ADMIN_DATA);
		User admin = user(Role.ADMIN);
		getAs(dataAdmin, "/api/admin/reservations?status=CONFIRMED&providerType=ARTISAN").andExpect(status().isOk())
			.andExpect(jsonPath("$.data[0].id").value(id))
			.andExpect(jsonPath("$.data[0].client.email").value(client.getEmail()));
		getAs(dataAdmin, "/api/admin/reservations?reference=" + reservation(id).getReference().toLowerCase())
			.andExpect(jsonPath("$.data.length()").value(1));
		postAs(dataAdmin, "/api/admin/reservations/" + id + "/cancel", "{\"reason\":\"Fraud check\"}")
			.andExpect(status().isForbidden());
		postAs(admin, "/api/admin/reservations/" + id + "/cancel", null).andExpect(status().isBadRequest());
		postAs(admin, "/api/admin/reservations/" + id + "/cancel", "{\"reason\":\"Fraud check\"}")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.status").value("CANCELLED"))
			.andExpect(jsonPath("$.data.cancelledBy").value("ADMIN"))
			.andExpect(jsonPath("$.data.payment.status").value("REFUNDED"))
			.andExpect(jsonPath("$.data.statusHistory[3].byRole").value("ADMIN"));
		assertThat(reservation(id).getStatus()).isEqualTo(ReservationStatus.CANCELLED);
	}

	@Test
	void aDeclinedCardEndsTheBookingAndFreesTheSeats() throws Exception {
		ResultActions created = book(client, "WORKSHOP", productId, at("13:00"), 4, null).andExpect(status().isCreated());
		String id = read(created, "$.data.reservation.id");
		pay(read(created, "$.data.payment.clientSecret"), "FAILED").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.status").value("FAILED"));
		assertThat(reservation(id).getStatus()).isEqualTo(ReservationStatus.EXPIRED);
		assertThat(slots("workshop", productId).get(2)).containsEntry("seatsLeft", 4);
		pay("not-a-secret", "SUCCEEDED").andExpect(status().isNotFound());
	}

	@Test
	void aBookingMustMatchTheOffering() throws Exception {
		book(client, "WORKSHOP", productId, at("09:00"), 5, null).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.participants").value("At most 4 people per session"));
		book(client, "WORKSHOP", productId, at("09:00"), null, null).andExpect(status().isBadRequest());
		book(client, "WORKSHOP", productId, at("10:00"), 1, null).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("BOOKING_SLOT_UNAVAILABLE"));
		book(client, "WORKSHOP", productId, Instant.now().plus(2, ChronoUnit.HOURS).toString(), 1, null)
			.andExpect(status().isConflict());
		book(client, "GUIDE", guideId, at("09:00"), 1, null).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.hours").exists());
		book(client, "GUIDE", guideId, at("09:00"), 1, 9).andExpect(status().isBadRequest());
		book(client, "GUIDE", guideId, at("09:15"), 1, 2).andExpect(status().isConflict());
		book(client, "GUIDE", guideId, at("17:00"), 1, 2).andExpect(status().isConflict());
		book(client, "EXPERIENCE", productId, at("09:00"), 1, null).andExpect(status().isNotFound());
		book(artisan, "WORKSHOP", productId, at("09:00"), 1, null).andExpect(status().isForbidden());
	}
}
