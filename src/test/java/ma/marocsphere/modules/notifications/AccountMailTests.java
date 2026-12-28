package ma.marocsphere.modules.notifications;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.database.Transactions;
import ma.marocsphere.modules.bookings.BookingApiTest;
import ma.marocsphere.modules.catalog.models.Product;
import ma.marocsphere.modules.mail.models.MailTemplate;
import ma.marocsphere.modules.mail.models.OutboxMail;
import ma.marocsphere.modules.payouts.events.PayoutEvents;
import ma.marocsphere.modules.payouts.models.Payout;
import ma.marocsphere.modules.payouts.services.EarningService;
import ma.marocsphere.modules.reviews.events.ReviewEvents;
import ma.marocsphere.modules.reviews.models.Review;
import ma.marocsphere.modules.users.models.EmailTopic;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.services.UserService;
import ma.marocsphere.support.Mailbox;
import ma.marocsphere.support.SimultaneousSaves;
import ma.marocsphere.support.TestUsers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.data.mongodb.core.query.Query;

/** The mails about payouts, bank accounts, listings and reviews (launch plan P1.2, D-78). */
class AccountMailTests extends BookingApiTest {

	@Autowired
	EarningService earnings;

	@Autowired
	UserService accounts;

	@Autowired
	ConfigurableApplicationContext context;

	@Autowired
	ApplicationEventPublisher events;

	@Autowired
	Transactions transactions;

	OutboxMail only(User who) {
		List<OutboxMail> mails = Mailbox.of(mongo, who);
		assertThat(mails).hasSize(1);
		return mails.getFirst();
	}

	String artisanId() {
		return artisans.findByUserId(artisan.getId()).orElseThrow().getId();
	}

	void completedWorkshop() throws Exception {
		String id = confirmedWorkshop();
		Instant end = Instant.now().minus(Duration.ofHours(1));
		shift(id, end.minus(Duration.ofHours(2)), end);
		postAs(artisan, "/api/artisan/reservations/" + id + "/complete", null).andExpect(status().isOk());
		Mailbox.empty(mongo);
	}

	void saveAccount() throws Exception {
		putAs(artisan, "/api/artisan/payout-account", """
				{"holderName":"Fatima Zahra","bankName":"Banque test","rib":"999000000000000000000170",
				 "currentPassword":"%s"}""".formatted(TestUsers.PASSWORD)).andExpect(status().isOk());
	}

	void review(int rating) throws Exception {
		postAs(client, "/api/client/reviews",
				"{\"targetType\":\"ARTISAN\",\"targetId\":\"%s\",\"rating\":%d,\"comment\":\"Lovely\"}"
					.formatted(artisanId(), rating))
			.andExpect(status().is2xxSuccessful());
	}

	@Test
	void eachChangeOfTheBankAccountIsToldWithItsLastDigitsOnly() throws Exception {
		saveAccount();
		OutboxMail mail = only(artisan);
		assertThat(mail.getTemplate()).isEqualTo(MailTemplate.PAYOUT_ACCOUNT_CHANGED);
		assertThat(mail.getText()).contains("0170").doesNotContain("00000", "Fatima Zahra");
		assertThat(mail.getHtml()).contains("href=\"https://partner.example.test/payout-account\"");
		saveAccount();
		assertThat(Mailbox.kinds(mongo, artisan)).hasSize(2);
	}

	String payout(User boss) throws Exception {
		completedWorkshop();
		saveAccount();
		earnings.release(Instant.now().plus(Duration.ofDays(30)));
		Mailbox.empty(mongo);
		return read(postAs(boss, "/api/admin/payouts",
				"{\"beneficiaryType\":\"ARTISAN\",\"beneficiaryId\":\"%s\"}".formatted(artisanId()))
			.andExpect(status().isCreated()), "$.data.id");
	}

	void tellAgain(Object event) {
		transactions.write(() -> {
			events.publishEvent(event);
			return null;
		});
	}

	@Test
	void aPayoutIsToldOnceItIsPaid() throws Exception {
		User boss = user(Role.SUPER_ADMIN);
		String id = payout(boss);
		OutboxMail prepared = only(artisan);
		assertThat(prepared.getTemplate()).isEqualTo(MailTemplate.PAYOUT_PREPARED);
		assertThat(prepared.getText()).contains("380.00\u00a0MAD");
		assertThat(prepared.getHtml()).contains("href=\"https://partner.example.test/payouts/" + id + "\"");
		Mailbox.empty(mongo);
		postAs(boss, "/api/admin/payouts/" + id + "/mark-paid", "{\"bankReference\":\"VIR-1\"}")
			.andExpect(status().isOk());
		tellAgain(new PayoutEvents.Paid(mongo.findById(id, Payout.class)));
		OutboxMail mail = only(artisan);
		assertThat(mail.getTemplate()).isEqualTo(MailTemplate.PAYOUT_PAID);
		assertThat(mail.getText()).contains("380.00\u00a0MAD");
		assertThat(mail.getHtml()).contains("href=\"https://partner.example.test/payouts/" + id + "\"");
	}

	@Test
	void aPayoutThatFailedIsToldWithItsReason() throws Exception {
		User boss = user(Role.SUPER_ADMIN);
		String id = payout(boss);
		Mailbox.empty(mongo);
		postAs(boss, "/api/admin/payouts/" + id + "/mark-failed", "{\"reason\":\"The account is closed\"}")
			.andExpect(status().isOk());
		OutboxMail mail = only(artisan);
		assertThat(mail.getTemplate()).isEqualTo(MailTemplate.PAYOUT_FAILED);
		assertThat(mail.getText()).contains("380.00\u00a0MAD", "The account is closed");
		assertThat(mail.getHtml()).contains("href=\"https://partner.example.test/payouts/" + id + "\"");
	}

	@Test
	void twoStaffMarkingAPayoutPaidAtOnceGetOneConflict() throws Exception {
		User boss = user(Role.SUPER_ADMIN);
		String path = "/api/admin/payouts/" + payout(boss) + "/mark-paid";
		List<Integer> answers = SimultaneousSaves
			.run(context, Payout.class,
					List.of(() -> postAs(boss, path, "{\"bankReference\":\"VIR-1\"}"),
							() -> postAs(boss, path, "{\"bankReference\":\"VIR-2\"}")))
			.stream()
			.map(r -> r.andReturn().getResponse().getStatus())
			.toList();
		assertThat(answers).containsExactlyInAnyOrder(200, 409);
		assertThat(Mailbox.kinds(mongo, artisan)).containsExactly(MailTemplate.PAYOUT_PREPARED,
				MailTemplate.PAYOUT_PAID);
	}

	@Test
	void hidingAListingAndShowingItAgainAreToldEachTime() throws Exception {
		User admin = user(Role.ADMIN);
		String product = "/api/admin/products/" + productId;
		for (int i = 0; i < 2; i++) {
			postAs(admin, product + "/hide", "{\"reason\":\"Wrong photos\"}").andExpect(status().isOk());
			postAs(admin, product + "/unhide", null).andExpect(status().isOk());
		}
		assertThat(Mailbox.kinds(mongo, artisan)).containsExactly(MailTemplate.LISTING_HIDDEN,
				MailTemplate.LISTING_SHOWN, MailTemplate.LISTING_HIDDEN, MailTemplate.LISTING_SHOWN);
		OutboxMail hidden = Mailbox.of(mongo, artisan).getFirst();
		assertThat(hidden.getText()).contains("Tajine workshop", "Wrong photos").doesNotContain("stop-emails");
		assertThat(hidden.getHtml()).contains("href=\"https://partner.example.test/products/" + productId + "\"");

		postAs(admin, "/api/admin/experiences/" + experienceId + "/hide", "{\"reason\":\"Unsafe\"}")
			.andExpect(status().isOk());
		assertThat(only(guide).getText()).contains("Médina walk", "Unsafe",
				"https://partner.example.test/experiences/" + experienceId);
	}

	/** The change that loses is undone with its mail, and is still answered 409. */
	@Test
	void twoStaffHidingTheSameProductAtOnceWriteOneMail() throws Exception {
		User one = user(Role.ADMIN);
		User two = user(Role.ADMIN);
		String path = "/api/admin/products/" + productId + "/hide";
		List<Integer> answers = SimultaneousSaves
			.run(context, Product.class,
					List.of(() -> postAs(one, path, "{\"reason\":\"One\"}"), () -> postAs(two, path, "{\"reason\":\"Two\"}")))
			.stream()
			.map(r -> r.andReturn().getResponse().getStatus())
			.toList();
		assertThat(answers).containsExactlyInAnyOrder(200, 409);
		assertThat(Mailbox.kinds(mongo, artisan)).containsExactly(MailTemplate.LISTING_HIDDEN);
	}

	@Test
	void aReviewIsToldOnceAndItsMailCanBeStopped() throws Exception {
		completedWorkshop();
		review(4);
		tellAgain(new ReviewEvents.Received(mongo.findOne(new Query(), Review.class)));
		OutboxMail mail = only(artisan);
		assertThat(mail.getTemplate()).isEqualTo(MailTemplate.REVIEW_RECEIVED);
		assertThat(mail.getText()).contains("4 out of 5", "https://partner.example.test/reviews")
			.contains("https://www.example.test/stop-emails?kind=REVIEWS&token=" + artisan.getId() + ".")
			.doesNotContain("Lovely");
	}

	@Test
	void whoSwitchedReviewsOffGetsNoneButStillHearsAboutMoney() throws Exception {
		completedWorkshop();
		accounts.addEmailTopicOff(artisan.getId(), EmailTopic.REVIEWS);
		review(5);
		assertThat(Mailbox.of(mongo, artisan)).isEmpty();
		saveAccount();
		assertThat(Mailbox.kinds(mongo, artisan)).containsExactly(MailTemplate.PAYOUT_ACCOUNT_CHANGED);
	}
}
