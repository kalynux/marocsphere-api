package ma.marocsphere.modules.bookings;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.modules.bookings.dto.BookingDtos;
import ma.marocsphere.modules.bookings.models.OfferingType;
import ma.marocsphere.modules.bookings.models.Reservation;
import ma.marocsphere.modules.bookings.models.ReservationStatus;
import ma.marocsphere.modules.payments.models.PaymentStatus;
import ma.marocsphere.modules.users.models.User;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.test.web.servlet.ResultActions;

/** One provider, one session at a time (D-54); bookings racing for the same time; the jobs (D-10). */
class BookingRulesTests extends BookingApiTest {

	// ── One session at a time ────────────────────────────────────────────────

	@Test
	void anExperienceBookingClosesThePrivateTourAtThatTimeAndTheReverse() throws Exception {
		book(client, "EXPERIENCE", experienceId, at("09:00"), 2, null).andExpect(status().isCreated());

		getAs(null, "/api/public/offerings/guide/" + guideId + "/slots?from=" + day + "&to=" + day)
			.andExpect(jsonPath("$.data.ranges.length()").value(1))
			.andExpect(jsonPath("$.data.ranges[0].startAt").value(at("12:00")));
		book(client(), "GUIDE", guideId, at("11:00"), 1, 2).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("BOOKING_SLOT_UNAVAILABLE"));

		book(client(), "GUIDE", guideId, at("15:00"), 1, 2).andExpect(status().isCreated());
		List<Map<String, Object>> slots = slots("experience", experienceId);
		assertThat(slots).extracting(s -> s.get("seatsLeft")).containsExactly(6, 0);
		book(client(), "EXPERIENCE", experienceId, at("14:00"), 1, null).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("BOOKING_SLOT_UNAVAILABLE"));
		// Others still share the 09:00 session.
		book(client(), "EXPERIENCE", experienceId, at("09:00"), 6, null).andExpect(status().isCreated());
		book(client(), "EXPERIENCE", experienceId, at("09:00"), 1, null).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("BOOKING_SLOT_FULL"))
			.andExpect(jsonPath("$.error.details.seatsLeft").value(0));
	}

	@Test
	void theLastSeatsGoToExactlyAsManyClientsWhenTheyBookAtOnce() throws Exception {
		List<User> racers = new ArrayList<>();
		for (int i = 0; i < 8; i++) {
			racers.add(client());
		}
		Instant start = Instant.parse(at("09:00"));
		List<Outcome> outcomes = race(racers.stream()
			.map(c -> (Callable<Object>) () -> bookings.create(c.getId(), new BookingDtos.BookingRequest(
					OfferingType.WORKSHOP, productId, start, 1, null, null)))
			.toList());

		assertThat(outcomes.stream().filter(Outcome::ok)).hasSize(4);
		assertThat(outcomes.stream().filter(o -> !o.ok()).map(Outcome::code))
			.allMatch(code -> code.equals("BOOKING_SLOT_FULL") || code.equals("CONFLICT"));
		assertThat(mongo.count(Query.query(Criteria.where("status").is(ReservationStatus.PENDING_PAYMENT)),
				Reservation.class)).isEqualTo(4);
	}

	@Test
	void twoOfferingsOfOneGuideBookedAtOnceNeverBothSucceed() throws Exception {
		for (int round = 0; round < 3; round++) {
			String slot = at(round == 0 ? "09:00" : round == 1 ? "14:00" : "09:00");
			if (round == 2) {
				mongo.remove(new Query(), Reservation.class);
			}
			User a = client();
			User b = client();
			Instant start = Instant.parse(slot);
			List<Outcome> outcomes = race(List.of(
					() -> bookings.create(a.getId(), new BookingDtos.BookingRequest(OfferingType.EXPERIENCE, experienceId,
							start, 1, null, null)),
					() -> bookings.create(b.getId(), new BookingDtos.BookingRequest(OfferingType.GUIDE, guideId,
							start.plus(Duration.ofHours(1)), 1, 2, null))));
			assertThat(outcomes.stream().filter(Outcome::ok)).as("round " + round).hasSize(1);
		}
	}

	record Outcome(boolean ok, String code) {
	}

	/** Runs every task at the same moment, each on its own thread. */
	static List<Outcome> race(List<Callable<Object>> tasks) throws Exception {
		ExecutorService pool = Executors.newFixedThreadPool(tasks.size());
		CountDownLatch go = new CountDownLatch(1);
		try {
			List<Future<Outcome>> futures = new ArrayList<>();
			for (Callable<Object> task : tasks) {
				futures.add(pool.submit(() -> {
					go.await();
					try {
						task.call();
						return new Outcome(true, null);
					}
					catch (AppException ex) {
						return new Outcome(false, ex.code().name());
					}
				}));
			}
			go.countDown();
			List<Outcome> outcomes = new ArrayList<>();
			for (Future<Outcome> f : futures) {
				outcomes.add(f.get(60, TimeUnit.SECONDS));
			}
			return outcomes;
		}
		finally {
			pool.shutdownNow();
		}
	}

	// ── Jobs ─────────────────────────────────────────────────────────────────

	@Test
	void unpaidBookingsExpireAndFreeTheirSeats() throws Exception {
		String id = read(book(client, "WORKSHOP", productId, at("09:00"), 4, null).andExpect(status().isCreated()),
				"$.data.reservation.id");
		assertThat(slots("workshop", productId).getFirst()).containsEntry("seatsLeft", 0);
		assertThat(reservations.expireUnpaid(Instant.now())).isZero();

		assertThat(reservations.expireUnpaid(Instant.now().plus(Duration.ofMinutes(31)))).isEqualTo(1);
		assertThat(reservation(id).getStatus()).isEqualTo(ReservationStatus.EXPIRED);
		assertThat(reservation(id).getStatusHistory().getLast().byRole()).isEqualTo("SYSTEM");
		assertThat(paymentOf(id).getStatus()).isEqualTo(PaymentStatus.CANCELLED);
		assertThat(slots("workshop", productId).getFirst()).containsEntry("seatsLeft", 4);
	}

	@Test
	void anUnpaidBookingPastItsTimeNoLongerHoldsTheSeatsEvenBeforeTheJob() throws Exception {
		ResultActions late = book(client, "WORKSHOP", productId, at("09:00"), 4, null).andExpect(status().isCreated());
		String id = read(late, "$.data.reservation.id");
		mongo.updateFirst(Query.query(Criteria.where("_id").is(id)),
				new Update().set("paymentDueBy", Instant.now().minusSeconds(1)), Reservation.class);

		book(client(), "WORKSHOP", productId, at("09:00"), 4, null).andExpect(status().isCreated());
		// Paying now is too late: the card is released at once.
		pay(read(late, "$.data.payment.clientSecret"), "SUCCEEDED").andExpect(status().isOk());
		assertThat(reservation(id).getStatus()).isEqualTo(ReservationStatus.EXPIRED);
		assertThat(paymentOf(id).getStatus()).isEqualTo(PaymentStatus.CANCELLED);
	}

	@Test
	void bookingsTheProviderDidNotAnswerExpire() throws Exception {
		String id = bookAndPay(client, "EXPERIENCE", experienceId, at("09:00"), 2, null);
		Instant confirmBy = reservation(id).getConfirmBy();
		assertThat(reservations.expireUnconfirmed(confirmBy.minusSeconds(1))).isZero();
		assertThat(reservations.expireUnconfirmed(confirmBy)).isEqualTo(1);
		assertThat(reservation(id).getStatus()).isEqualTo(ReservationStatus.EXPIRED);
		assertThat(paymentOf(id).getStatus()).isEqualTo(PaymentStatus.CANCELLED);
	}

	@Test
	void confirmedSessionsLongOverAreCompleted() throws Exception {
		String id = confirmedWorkshop();
		Instant end = Instant.now().minus(Duration.ofHours(47));
		shift(id, end.minus(Duration.ofHours(2)), end);
		assertThat(reservations.autoComplete(Instant.now())).isZero();
		assertThat(reservations.autoComplete(Instant.now().plus(Duration.ofHours(2)))).isEqualTo(1);
		assertThat(reservation(id).getStatus()).isEqualTo(ReservationStatus.COMPLETED);
	}

	@Test
	void aCompletedExperienceCountsInItsBookingsButANoShowDoesNot() throws Exception {
		for (String close : new String[] { "no-show", "complete" }) {
			String id = bookAndPay(client, "EXPERIENCE", experienceId, at(close.equals("complete") ? "09:00" : "14:00"), 2, null);
			postAs(guide, "/api/guide/reservations/" + id + "/accept", null).andExpect(status().isOk());
			Instant end = Instant.now().minusSeconds(60);
			shift(id, end.minus(Duration.ofHours(3)), end);
			postAs(guide, "/api/guide/reservations/" + id + "/" + close, null).andExpect(status().isOk());
		}
		assertThat(experiences.findById(experienceId).orElseThrow().getBookingsCount()).isEqualTo(1);
	}
}
