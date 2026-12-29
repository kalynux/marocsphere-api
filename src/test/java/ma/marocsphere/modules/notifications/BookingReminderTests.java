package ma.marocsphere.modules.notifications;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import ma.marocsphere.modules.bookings.BookingApiTest;
import ma.marocsphere.modules.bookings.models.Reservation;
import ma.marocsphere.modules.mail.models.MailTemplate;
import ma.marocsphere.modules.mail.models.OutboxMail;
import ma.marocsphere.modules.notifications.models.Notification;
import ma.marocsphere.modules.notifications.models.NotificationKind;
import ma.marocsphere.modules.payments.providers.PaymentProvider;
import ma.marocsphere.modules.reviews.services.ReviewInvitations;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.support.Mailbox;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

/** The reminders of a booking and the invitation to review a session (launch plan P2.6, D-90). */
class BookingReminderTests extends BookingApiTest {

	static final Duration SECOND = Duration.ofSeconds(1);

	@MockitoSpyBean
	PaymentProvider provider;

	@Autowired
	ReviewInvitations invitations;

	List<Notification> bell(User who, NotificationKind kind) {
		return mongo.find(Query.query(Criteria.where("userId").is(who.getId()).and("kind").is(kind)), Notification.class);
	}

	List<OutboxMail> mails(User who, MailTemplate template) {
		return Mailbox.of(mongo, who).stream().filter(m -> m.getTemplate() == template).toList();
	}

	/** As if the booking had gone to its current status then, with this deadline. */
	void waitingSince(String id, Instant since, Instant confirmBy) {
		mongo.updateFirst(Query.query(Criteria.where("_id").is(id)),
				new Update().set("statusHistory.$[].at", since).set("confirmBy", confirmBy), Reservation.class);
	}

	void phoneOf(User who, String phone) {
		who.setPhone(phone);
		users.save(who);
	}

	// ── A booking to answer ──────────────────────────────────────────────────

	@Test
	void theProviderIsRemindedOnceTwelveHoursBeforeTheBookingExpires() throws Exception {
		String id = bookAndPay(client, "WORKSHOP", productId, at("09:00"), 2, null);
		Instant due = reservation(id).getConfirmBy().minus(Duration.ofHours(12));

		assertThat(reservations.remindToAnswer(due.minus(SECOND))).isZero();
		assertThat(bell(artisan, NotificationKind.PROVIDER_BOOKING_REMINDER)).isEmpty();

		assertThat(reservations.remindToAnswer(due)).isEqualTo(1);
		assertThat(reservations.remindToAnswer(due.plus(Duration.ofHours(1)))).as("once").isZero();
		List<Notification> told = bell(artisan, NotificationKind.PROVIDER_BOOKING_REMINDER);
		assertThat(told).hasSize(1);
		assertThat(told.getFirst().getRefId()).isEqualTo(id);
		assertThat(told.getFirst().getData()).containsEntry("confirmBy", reservation(id).getConfirmBy().toString());
		List<OutboxMail> mails = mails(artisan, MailTemplate.BOOKING_ANSWER_REMINDER);
		assertThat(mails).hasSize(1);
		assertThat(mails.getFirst().getHtml())
			.contains("href=\"https://partner.example.test/reservations/" + id + "\"");
		assertThat(mails.getFirst().getExpiresAt()).isEqualTo(reservation(id).getConfirmBy());
		assertThat(mails(client, MailTemplate.BOOKING_ANSWER_REMINDER)).isEmpty();
	}

	@Test
	void aProviderWithLittleTimeIsRemindedHalfWay() throws Exception {
		String id = bookAndPay(client, "WORKSHOP", productId, at("09:00"), 2, null);
		Instant paid = Instant.parse("2027-03-01T08:00:00Z");
		waitingSince(id, paid, paid.plus(Duration.ofHours(4)));
		assertThat(reservations.remindToAnswer(paid.plus(Duration.ofMinutes(119)))).isZero();
		assertThat(reservations.remindToAnswer(paid.plus(Duration.ofMinutes(120)))).isEqualTo(1);
	}

	@Test
	void aBookingAnsweredOrExpiredIsNotRemindedOf() throws Exception {
		String accepted = confirmedWorkshop();
		assertThat(reservations.remindToAnswer(reservation(accepted).getConfirmBy().minus(Duration.ofHours(1)))).isZero();

		String late = bookAndPay(client, "WORKSHOP", productId, at("13:00"), 2, null);
		assertThat(reservations.remindToAnswer(reservation(late).getConfirmBy())).as("it is expiring").isZero();
		assertThat(bell(artisan, NotificationKind.PROVIDER_BOOKING_REMINDER)).isEmpty();
	}

	@Test
	void aReminderThatHasNotLeftIsWithdrawnByTheAnswer() throws Exception {
		String id = bookAndPay(client, "WORKSHOP", productId, at("09:00"), 2, null);
		reservations.remindToAnswer(reservation(id).getConfirmBy().minus(Duration.ofHours(1)));

		doThrow(new IllegalStateException("the processor is away")).when(provider).capture(any(), anyLong());
		postAs(artisan, "/api/artisan/reservations/" + id + "/accept", null).andExpect(status().is5xxServerError());
		assertThat(mails(artisan, MailTemplate.BOOKING_ANSWER_REMINDER)).as("still to answer").hasSize(1);

		postAs(artisan, "/api/artisan/reservations/" + id + "/reject", "{\"reason\":\"Closed\"}").andExpect(status().isOk());
		assertThat(mails(artisan, MailTemplate.BOOKING_ANSWER_REMINDER)).isEmpty();
	}

	// ── A session tomorrow ───────────────────────────────────────────────────

	@Test
	void theClientIsRemindedOfTheirSessionOnceADayBefore() throws Exception {
		phoneOf(artisan, "+212600000009");
		String id = confirmedWorkshop();
		Instant due = reservation(id).getStartAt().minus(Duration.ofHours(24));

		assertThat(reservations.remindOfSession(due.minus(SECOND))).isZero();
		assertThat(reservations.remindOfSession(due)).isEqualTo(1);
		assertThat(reservations.remindOfSession(due.plus(Duration.ofHours(2)))).as("once").isZero();

		List<Notification> told = bell(client, NotificationKind.CLIENT_BOOKING_REMINDER);
		assertThat(told).hasSize(1);
		assertThat(told.getFirst().getData()).containsEntry("startAt", reservation(id).getStartAt().toString());
		assertThat(told.getFirst().getData().toString() + told.getFirst().getMessage()).as("no phone is stored")
			.doesNotContain("+212600000009");
		List<OutboxMail> mails = mails(client, MailTemplate.BOOKING_SESSION_REMINDER);
		assertThat(mails).hasSize(1);
		assertThat(mails.getFirst().getText()).contains("+212600000009", "12 rue des potiers", "Safi", "09:00");
		assertThat(mails.getFirst().getHtml()).contains("href=\"https://www.example.test/account/bookings/" + id + "\"");
		assertThat(mails.getFirst().getExpiresAt()).isEqualTo(reservation(id).getStartAt());
	}

	@Test
	void anExperienceSaysItsMeetingPointAndATourToAgreeOnOne() throws Exception {
		String walk = bookAndPay(client, "EXPERIENCE", experienceId, at("09:00"), 2, null);
		postAs(guide, "/api/guide/reservations/" + walk + "/accept", null).andExpect(status().isOk());
		String tour = bookAndPay(client, "GUIDE", guideId, at("14:00"), 2, 2);
		postAs(guide, "/api/guide/reservations/" + tour + "/accept", null).andExpect(status().isOk());

		assertThat(reservations.remindOfSession(reservation(walk).getStartAt().minus(Duration.ofHours(1)))).isEqualTo(2);
		List<OutboxMail> mails = mails(client, MailTemplate.BOOKING_SESSION_REMINDER);
		assertThat(mails).hasSize(2);
		assertThat(mails).anySatisfy(m -> assertThat(m.getText()).contains("Café de France, Marrakech")
			.as("a guide without a phone").doesNotContain("Phone number"));
		assertThat(mails).anySatisfy(m -> assertThat(m.getText()).contains("The meeting point is not set"));
		assertThat(bell(client, NotificationKind.CLIENT_BOOKING_REMINDER))
			.anySatisfy(n -> assertThat(n.getData()).containsEntry("meetingPoint", "Café de France"));
	}

	@Test
	void aBookingConfirmedOnTheLastDayIsNotRemindedOf() throws Exception {
		String id = confirmedWorkshop();
		Instant soon = Instant.now().plus(Duration.ofHours(23));
		shift(id, soon, soon.plus(Duration.ofHours(2)));
		assertThat(reservations.remindOfSession(Instant.now().plus(Duration.ofHours(1)))).isZero();
		assertThat(bell(client, NotificationKind.CLIENT_BOOKING_REMINDER)).isEmpty();
	}

	@Test
	void aCancelledSessionIsNotRemindedOf() throws Exception {
		String before = confirmedWorkshop();
		postAs(client, "/api/client/reservations/" + before + "/cancel", "{}").andExpect(status().isOk());
		assertThat(reservations.remindOfSession(reservation(before).getStartAt().minus(Duration.ofHours(3)))).isZero();

		String after = bookAndPay(client, "WORKSHOP", productId, at("11:00"), 2, null);
		postAs(artisan, "/api/artisan/reservations/" + after + "/accept", null).andExpect(status().isOk());
		assertThat(reservations.remindOfSession(reservation(after).getStartAt().minus(Duration.ofHours(3)))).isEqualTo(1);
		postAs(client, "/api/client/reservations/" + after + "/cancel", "{}").andExpect(status().isOk());
		assertThat(mails(client, MailTemplate.BOOKING_SESSION_REMINDER)).as("it had not left").isEmpty();
	}

	@Test
	void theClientReadsThePhoneOnceTheBookingIsConfirmed() throws Exception {
		phoneOf(artisan, "+212600000009");
		String id = bookAndPay(client, "WORKSHOP", productId, at("09:00"), 2, null);
		getAs(client, "/api/client/reservations/" + id).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.provider.phone").value((Object) null));
		postAs(artisan, "/api/artisan/reservations/" + id + "/accept", null).andExpect(status().isOk());
		getAs(client, "/api/client/reservations/" + id).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.provider.phone").value("+212600000009"));
		getAs(client, "/api/client/reservations").andExpect(status().isOk())
			.andExpect(jsonPath("$.data[0].provider.phone").value("+212600000009"));
		getAs(client(), "/api/client/reservations/" + id).andExpect(status().isNotFound());
	}

	// ── The invitation to review ─────────────────────────────────────────────

	/** Accepted, over, and completed by the artisan now. */
	String completedAt(String time) throws Exception {
		String id = bookAndPay(client, "WORKSHOP", productId, at(time), 2, null);
		postAs(artisan, "/api/artisan/reservations/" + id + "/accept", null).andExpect(status().isOk());
		Instant end = Instant.now().minus(Duration.ofHours(1));
		shift(id, end.minus(Duration.ofHours(2)), end);
		postAs(artisan, "/api/artisan/reservations/" + id + "/complete", null).andExpect(status().isOk());
		return id;
	}

	Instant completion(String id) {
		return reservation(id).getStatusHistory().getLast().at();
	}

	void review() throws Exception {
		postAs(client, "/api/client/reviews", "{\"targetType\":\"ARTISAN\",\"targetId\":\"%s\",\"rating\":5}"
			.formatted(artisans.findByUserId(artisan.getId()).orElseThrow().getId())).andExpect(status().is2xxSuccessful());
	}

	@Test
	void theClientIsInvitedToReviewOnceADayAfterTheSession() throws Exception {
		String id = completedAt("09:00");
		Instant due = completion(id).plus(Duration.ofDays(1));
		assertThat(invitations.send(due.minus(SECOND))).isZero();
		assertThat(invitations.send(due)).isEqualTo(1);
		assertThat(invitations.send(due.plus(Duration.ofHours(1)))).isZero();

		List<OutboxMail> mails = mails(client, MailTemplate.REVIEW_INVITATION);
		assertThat(mails).hasSize(1);
		assertThat(mails.getFirst().getText()).contains("Tajine workshop", "/stop-emails?kind=REVIEWS");
		assertThat(mails.getFirst().getHtml()).contains("href=\"https://www.example.test/account/bookings/" + id + "\"");
		assertThat(mongo.find(Query.query(Criteria.where("userId").is(client.getId())), Notification.class))
			.extracting(Notification::getKind)
			.as("the bell invited them when the session was completed, and only then")
			.containsExactlyInAnyOrder(NotificationKind.CLIENT_BOOKING_CONFIRMED, NotificationKind.CLIENT_BOOKING_COMPLETED);

		String again = completedAt("11:00");
		assertThat(invitations.send(completion(again).plus(Duration.ofDays(2)))).as("once per artisan").isZero();
	}

	@Test
	void whoReviewedAlreadyIsNotInvited() throws Exception {
		String id = completedAt("09:00");
		review();
		assertThat(invitations.send(completion(id).plus(Duration.ofDays(2)))).isZero();
		assertThat(mails(client, MailTemplate.REVIEW_INVITATION)).isEmpty();
	}

	@Test
	void anInvitationThatHasNotLeftIsWithdrawnByTheReview() throws Exception {
		String id = completedAt("09:00");
		assertThat(invitations.send(completion(id).plus(Duration.ofDays(2)))).isEqualTo(1);
		review();
		assertThat(mails(client, MailTemplate.REVIEW_INVITATION)).isEmpty();
	}

	@Test
	void anOldSessionIsNotAskedAbout() throws Exception {
		String id = completedAt("09:00");
		assertThat(invitations.send(completion(id).plus(Duration.ofDays(7)))).isZero();
	}

	@Test
	void theReviewsSwitchStopsTheInvitation() throws Exception {
		String id = completedAt("09:00");
		putAs(client, "/api/account/email-preferences", "{\"reviews\":false,\"messages\":true}").andExpect(status().isOk());
		assertThat(invitations.send(completion(id).plus(Duration.ofDays(1)))).isZero();
		assertThat(mails(client, MailTemplate.REVIEW_INVITATION)).isEmpty();

		putAs(client, "/api/account/email-preferences", "{\"reviews\":true,\"messages\":true}").andExpect(status().isOk());
		assertThat(invitations.send(completion(id).plus(Duration.ofDays(2)))).as("not used up while it was off").isEqualTo(1);
		assertThat(mails(client, MailTemplate.REVIEW_INVITATION)).hasSize(1);
	}

	@Test
	void aSuspendedClientIsInvitedOnlyOnceTheyAreBack() throws Exception {
		String id = completedAt("09:00");
		Query theClient = Query.query(Criteria.where("_id").is(client.getId()));
		mongo.updateFirst(theClient, Update.update("status", "SUSPENDED"), User.class);
		assertThat(invitations.send(completion(id).plus(Duration.ofDays(1)))).isZero();
		mongo.updateFirst(theClient, Update.update("status", "ENABLED"), User.class);
		assertThat(invitations.send(completion(id).plus(Duration.ofDays(2)))).isEqualTo(1);
	}

	@Test
	void aClosedArtisanIsNotToReview() throws Exception {
		String id = completedAt("09:00");
		mongo.updateFirst(Query.query(Criteria.where("_id").is(artisan.getId())), Update.update("status", "CLOSED"),
				User.class);
		assertThat(invitations.send(completion(id).plus(Duration.ofDays(1)))).isZero();
	}
}
