package ma.marocsphere.modules.notifications;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.database.Transactions;
import ma.marocsphere.modules.bookings.BookingApiTest;
import ma.marocsphere.modules.bookings.events.ReservationEvents;
import ma.marocsphere.modules.bookings.models.ReservationStatus;
import ma.marocsphere.modules.mail.models.MailLanguage;
import ma.marocsphere.modules.mail.models.MailTemplate;
import ma.marocsphere.modules.mail.models.OutboxMail;
import ma.marocsphere.modules.payments.providers.PaymentProvider;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.models.UserStatus;
import ma.marocsphere.support.Mailbox;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

/** The mails of a booking (launch plan P1.2, D-78): who gets which, when it may leave, and only once. */
class BookingMailTests extends BookingApiTest {

	@MockitoSpyBean
	PaymentProvider provider;

	@Autowired
	ApplicationEventPublisher events;

	@Autowired
	Transactions transactions;

	List<MailTemplate> kinds(User who) {
		return Mailbox.kinds(mongo, who);
	}

	OutboxMail only(User who) {
		List<OutboxMail> mails = Mailbox.of(mongo, who);
		assertThat(mails).hasSize(1);
		return mails.getFirst();
	}

	void speaks(User who, String language) {
		who.setPreferredLanguage(language);
		users.save(who);
	}

	static void mayLeaveNow(OutboxMail mail) {
		assertThat(mail.getNextAttemptAt()).isBeforeOrEqualTo(Instant.now());
	}

	@Test
	void theProviderIsAskedAndTheClientIsAnsweredEachInTheirLanguage() throws Exception {
		speaks(artisan, "ar");
		speaks(client, "fr");
		String id = bookAndPay(client, "WORKSHOP", productId, at("09:00"), 2, null);
		String reference = reservation(id).getReference();
		assertThat(kinds(client)).isEmpty();
		OutboxMail asked = only(artisan);
		assertThat(asked.getTemplate()).isEqualTo(MailTemplate.BOOKING_TO_ANSWER);
		assertThat(asked.getLanguage()).isEqualTo(MailLanguage.AR);
		assertThat(asked.getSubject()).contains(reference);
		assertThat(asked.getHtml()).contains("href=\"https://partner.example.test/reservations/" + id + "\"")
			.contains("Tajine workshop");
		mayLeaveNow(asked);

		postAs(artisan, "/api/artisan/reservations/" + id + "/accept", null).andExpect(status().isOk());
		OutboxMail confirmed = only(client);
		assertThat(confirmed.getTemplate()).isEqualTo(MailTemplate.BOOKING_CONFIRMED);
		assertThat(confirmed.getLanguage()).isEqualTo(MailLanguage.FR);
		assertThat(confirmed.getHtml()).contains("href=\"https://www.example.test/account/bookings/" + id + "\"");
		assertThat(confirmed.getText()).contains(reference, "400,00\u00a0MAD", "09:00")
			.doesNotContain("stop-emails");
		mayLeaveNow(confirmed);
		assertThat(kinds(artisan)).hasSize(1);
	}

	@Test
	void theMailWaitsForThePaymentProviderAndIsWithdrawnWhenItRefuses() throws Exception {
		String id = bookAndPay(client, "WORKSHOP", productId, at("09:00"), 2, null);
		List<OutboxMail> meanwhile = new ArrayList<>();
		doAnswer(call -> {
			meanwhile.addAll(Mailbox.of(mongo, client));
			throw new IllegalStateException("the processor is away");
		}).when(provider).capture(any(), anyLong());

		postAs(artisan, "/api/artisan/reservations/" + id + "/accept", null).andExpect(status().is5xxServerError())
			.andExpect(jsonPath("$.error.code").value("PAYMENT_UNAVAILABLE"));
		assertThat(meanwhile).hasSize(1);
		assertThat(meanwhile.getFirst().getNextAttemptAt()).as("it does not leave before the answer")
			.isAfter(Instant.now().plus(Duration.ofMinutes(3)));
		assertThat(reservation(id).getStatus()).isEqualTo(ReservationStatus.AWAITING_CONFIRMATION);
		assertThat(kinds(client)).isEmpty();

		doAnswer(call -> call.callRealMethod()).when(provider).capture(any(), anyLong());
		postAs(artisan, "/api/artisan/reservations/" + id + "/accept", null).andExpect(status().isOk());
		assertThat(only(client).getTemplate()).isEqualTo(MailTemplate.BOOKING_CONFIRMED);
		mayLeaveNow(only(client));
	}

	@Test
	void aRefusalCarriesItsReason() throws Exception {
		String id = bookAndPay(client, "WORKSHOP", productId, at("09:00"), 2, null);
		postAs(artisan, "/api/artisan/reservations/" + id + "/reject", "{\"reason\":\"The <kiln> is broken\"}")
			.andExpect(status().isOk());
		OutboxMail mail = only(client);
		assertThat(mail.getTemplate()).isEqualTo(MailTemplate.BOOKING_REJECTED);
		assertThat(mail.getText()).contains("The <kiln> is broken", "not charged");
		assertThat(mail.getHtml()).contains("The &lt;kiln&gt; is broken").doesNotContain("<kiln>");
	}

	@Test
	void aBookingNobodyAnsweredTellsBothOnce() throws Exception {
		String id = bookAndPay(client, "WORKSHOP", productId, at("09:00"), 2, null);
		Instant late = reservation(id).getConfirmBy();
		assertThat(reservations.expireUnconfirmed(late)).isEqualTo(1);
		assertThat(reservations.expireUnconfirmed(late)).isZero();
		assertThat(kinds(client)).containsExactly(MailTemplate.BOOKING_EXPIRED);
		assertThat(kinds(artisan)).containsExactly(MailTemplate.BOOKING_TO_ANSWER, MailTemplate.BOOKING_NOT_ANSWERED);
	}

	@Test
	void anUnpaidBookingTellsNobody() throws Exception {
		book(client, "WORKSHOP", productId, at("09:00"), 2, null).andExpect(status().isCreated());
		assertThat(reservations.expireUnpaid(Instant.now().plus(Duration.ofMinutes(31)))).isEqualTo(1);
		assertThat(kinds(client)).isEmpty();
		assertThat(kinds(artisan)).isEmpty();
	}

	@Test
	void aCancellationTellsTheOtherSideAndTheClientWhatComesBack() throws Exception {
		String byClient = confirmedWorkshop();
		Mailbox.empty(mongo);
		postAs(client, "/api/client/reservations/" + byClient + "/cancel", "{\"reason\":\"Private matter\"}")
			.andExpect(status().isOk());
		OutboxMail refund = only(client);
		assertThat(refund.getTemplate()).isEqualTo(MailTemplate.BOOKING_CANCELLED);
		assertThat(refund.getText()).contains("at your request", "refunded 400.00\u00a0MAD")
			.doesNotContain("Reason given", "Private matter");
		mayLeaveNow(refund);
		assertThat(only(artisan).getTemplate()).isEqualTo(MailTemplate.BOOKING_CANCELLED_PROVIDER);
		assertThat(only(artisan).getText()).contains("by the client").doesNotContain("Private matter");

		String byArtisan = confirmedWorkshop();
		Mailbox.empty(mongo);
		postAs(artisan, "/api/artisan/reservations/" + byArtisan + "/cancel", "{\"reason\":\"Sick\"}")
			.andExpect(status().isOk());
		assertThat(kinds(artisan)).isEmpty();
		OutboxMail mail = only(client);
		assertThat(mail.getTemplate()).isEqualTo(MailTemplate.BOOKING_CANCELLED);
		assertThat(mail.getText()).contains("by the artisan", "Sick", "refunded 400.00\u00a0MAD");
		mayLeaveNow(mail);
	}

	@Test
	void aClientWhoCancelsWithNothingToGetBackGetsNone() throws Exception {
		String notCharged = bookAndPay(client, "WORKSHOP", productId, at("09:00"), 2, null);
		postAs(client, "/api/client/reservations/" + notCharged + "/cancel", null).andExpect(status().isOk());

		String late = confirmedWorkshop();
		Instant start = Instant.now().plus(Duration.ofHours(5));
		shift(late, start, start.plus(Duration.ofHours(2)));
		Mailbox.empty(mongo);
		postAs(client, "/api/client/reservations/" + late + "/cancel", null).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.refundAmount").value(0));
		assertThat(kinds(client)).isEmpty();
		assertThat(kinds(artisan)).containsExactly(MailTemplate.BOOKING_CANCELLED_PROVIDER);
	}

	@Test
	void staffCancellingTellsBothWithTheReason() throws Exception {
		String id = bookAndPay(client, "WORKSHOP", productId, at("09:00"), 2, null);
		Mailbox.empty(mongo);
		postAs(user(Role.ADMIN), "/api/admin/reservations/" + id + "/cancel", "{\"reason\":\"Fraud check\"}")
			.andExpect(status().isOk());
		assertThat(only(client).getText()).contains("by MarocSphere", "Fraud check", "You were not charged");
		assertThat(only(artisan).getText()).contains("by MarocSphere", "Fraud check");
	}

	@Test
	void eachRefundHasItsMail() throws Exception {
		String id = confirmedWorkshop();
		Instant end = Instant.now().minus(Duration.ofHours(1));
		shift(id, end.minus(Duration.ofHours(2)), end);
		postAs(artisan, "/api/artisan/reservations/" + id + "/complete", null).andExpect(status().isOk());
		assertThat(kinds(client)).as("a completed session sends none (P2.6)")
			.containsExactly(MailTemplate.BOOKING_CONFIRMED);
		Mailbox.empty(mongo);

		User admin = user(Role.ADMIN);
		for (String amount : List.of("10000", "2550")) {
			postAs(admin, "/api/admin/reservations/" + id + "/refund",
					"{\"amount\":" + amount + ",\"reason\":\"Late start\"}")
				.andExpect(status().isOk());
		}
		assertThat(kinds(client)).containsExactly(MailTemplate.BOOKING_REFUNDED, MailTemplate.BOOKING_REFUNDED);
		assertThat(Mailbox.of(mongo, client).getFirst().getText()).contains("100.00\u00a0MAD");
		assertThat(Mailbox.of(mongo, client).getLast().getText()).contains("25.50\u00a0MAD");
	}

	@Test
	void aRefusedCancellationSendsNothing() throws Exception {
		String id = confirmedWorkshop();
		Mailbox.empty(mongo);
		doThrow(new IllegalStateException("the processor is away")).when(provider).refund(any(), anyLong(), any());
		postAs(artisan, "/api/artisan/reservations/" + id + "/cancel", "{\"reason\":\"Sick\"}")
			.andExpect(status().is5xxServerError());
		assertThat(reservation(id).getStatus()).isEqualTo(ReservationStatus.CONFIRMED);
		assertThat(kinds(client)).isEmpty();

		postAs(client, "/api/client/reservations/" + id + "/cancel", null).andExpect(status().is5xxServerError());
		assertThat(kinds(client)).as("no refund is announced that did not happen").isEmpty();
		assertThat(kinds(artisan)).isEmpty();
	}

	@Test
	void theSameEventToldTwiceIsOneMailAndOutsideATransactionNone() throws Exception {
		String id = bookAndPay(client, "WORKSHOP", productId, at("09:00"), 2, null);
		ReservationEvents.Moved again = new ReservationEvents.Moved(reservation(id), ReservationStatus.PENDING_PAYMENT);
		transactions.write(() -> {
			events.publishEvent(again);
			return null;
		});
		assertThat(kinds(artisan)).containsExactly(MailTemplate.BOOKING_TO_ANSWER);

		Mailbox.empty(mongo);
		events.publishEvent(again);
		assertThat(kinds(artisan)).isEmpty();
	}

	@Test
	void aSuspendedAccountIsStillToldAboutItsMoneyAndAClosedOneIsNot() throws Exception {
		String first = bookAndPay(client, "WORKSHOP", productId, at("09:00"), 2, null);
		client.setStatus(UserStatus.SUSPENDED);
		users.save(client);
		postAs(artisan, "/api/artisan/reservations/" + first + "/reject", "{\"reason\":\"Full\"}")
			.andExpect(status().isOk());
		assertThat(kinds(client)).containsExactly(MailTemplate.BOOKING_REJECTED);

		User other = client();
		String second = bookAndPay(other, "WORKSHOP", productId, at("13:00"), 1, null);
		other.setStatus(UserStatus.CLOSED);
		users.save(other);
		postAs(artisan, "/api/artisan/reservations/" + second + "/reject", "{\"reason\":\"Full\"}")
			.andExpect(status().isOk());
		assertThat(kinds(other)).isEmpty();
	}
}
