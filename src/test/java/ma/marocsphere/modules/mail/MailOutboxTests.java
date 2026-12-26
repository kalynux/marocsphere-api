package ma.marocsphere.modules.mail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

import ma.marocsphere.config.AppProperties;
import ma.marocsphere.config.EmailProperties;
import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.database.Collections;
import ma.marocsphere.modules.mail.dto.MailRecipient;
import ma.marocsphere.modules.mail.dto.NewMail;
import ma.marocsphere.modules.mail.mailers.MailFailure;
import ma.marocsphere.modules.mail.mailers.Mailer;
import ma.marocsphere.modules.mail.mailers.OutgoingMail;
import ma.marocsphere.modules.mail.models.MailLanguage;
import ma.marocsphere.modules.mail.models.MailStatus;
import ma.marocsphere.modules.mail.models.MailTemplate;
import ma.marocsphere.modules.mail.models.OutboxMail;
import ma.marocsphere.modules.mail.services.MailSender;
import ma.marocsphere.modules.mail.services.MailService;
import ma.marocsphere.modules.users.dto.AccountFields;
import ma.marocsphere.modules.users.models.UndeliverableReason;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.services.UserService;
import ma.marocsphere.support.ApiTest;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** The outbox and its sender (D-79), with a mailer that fails when the test says so and a chosen time. */
class MailOutboxTests extends ApiTest {

	@Autowired
	MailService mails;

	@Autowired
	UserService accounts;

	@Autowired
	EmailProperties props;

	@Autowired
	PlatformTransactionManager transactions;

	/** Takes every mail, unless told to fail. */
	static class StubMailer implements Mailer {

		final List<OutgoingMail> sent = new ArrayList<>();
		MailFailure.Kind failure;
		int calls;

		@Override
		public void send(OutgoingMail mail) throws MailFailure {
			calls++;
			if (failure != null) {
				throw new MailFailure(failure, "refused by the test");
			}
			sent.add(mail);
		}
	}

	StubMailer mailer;
	MailSender sender;
	User amina;
	Instant now;

	@BeforeEach
	void setUp() {
		mailer = new StubMailer();
		sender = sender("test", List.of());
		amina = user(Role.CLIENT);
		// Not before the mails are written, whose time is the real clock's.
		now = Instant.now().plusSeconds(60).truncatedTo(ChronoUnit.MILLIS);
	}

	MailSender sender(String environment, List<String> allowList) {
		return new MailSender(mongo, mailer, accounts, new AppProperties(environment),
				new EmailProperties(props.provider(), props.fromAddress(), props.fromName(), null, allowList, null, null,
						props.smtp()));
	}

	/** One round at this time. */
	static int due(MailSender sender, Instant at) {
		return sender.sendDue(Clock.fixed(at, ZoneOffset.UTC));
	}

	static NewMail mail(String event) {
		return NewMail.of(event, MailTemplate.TEST, "https://www.example.test");
	}

	OutboxMail only(String event) {
		List<OutboxMail> found = mails.ofEvent(event);
		assertThat(found).hasSize(1);
		return found.getFirst();
	}

	@Test
	void aMailIsSentOnceAndItsWordsAreErased() {
		assertThat(mails.write(amina, mail("order-paid:1"))).isTrue();
		assertThat(only("order-paid:1").getHtml()).contains("Hello Test");

		assertThat(due(sender, now)).isEqualTo(1);
		assertThat(due(sender, now.plus(Duration.ofDays(2)))).isZero();

		assertThat(mailer.sent).hasSize(1);
		assertThat(mailer.sent.getFirst().to()).isEqualTo(amina.getEmail());
		assertThat(mailer.sent.getFirst().subject()).isEqualTo("MarocSphere email test");
		OutboxMail m = only("order-paid:1");
		assertThat(m.getStatus()).isEqualTo(MailStatus.SENT);
		assertThat(m.getFinishedAt()).isEqualTo(now);
		Document raw = mongo.getCollection(Collections.MAIL_OUTBOX).find().first();
		assertThat(raw).containsKeys("recipient", "template", "createdAt").doesNotContainKeys("subject", "html", "text");
	}

	@Test
	void anEventToldTwiceWritesOneMailPerRecipientEvenOnceItIsSent() {
		User other = user(Role.ARTISAN);
		assertThat(mails.write(amina, mail("e"))).isTrue();
		assertThat(mails.write(amina, mail("e"))).isFalse();
		assertThat(mails.write(other, mail("e"))).isTrue();
		assertThat(due(sender, now)).isEqualTo(2);
		assertThat(mails.write(amina, mail("e"))).isFalse();
		assertThat(due(sender, now.plusSeconds(60))).isZero();
	}

	@Test
	void theMailFollowsTheTransactionOfTheChange() {
		TransactionTemplate tx = new TransactionTemplate(transactions);
		assertThatThrownBy(() -> tx.executeWithoutResult(s -> {
			mails.write(amina, mail("undone"));
			throw new IllegalStateException("the change fails");
		})).hasMessage("the change fails");
		assertThat(mails.ofEvent("undone")).isEmpty();

		// Told again inside another change: that change is not undone.
		mails.write(amina, mail("again"));
		tx.executeWithoutResult(s -> {
			assertThat(mails.write(amina, mail("again"))).isFalse();
			accounts.updateIdentity(amina.getId(), new AccountFields("Changed", "Name",
					null, null, "fr"));
		});
		assertThat(accounts.requireById(amina.getId()).getFirstName()).isEqualTo("Changed");
	}

	@Test
	void aFailedMailIsTriedAgainForAboutADayThenGivenUp() {
		mails.write(amina, mail("e"));
		mailer.failure = MailFailure.Kind.TRY_LATER;
		Instant start = now;
		Instant at = now;
		int attempts = 0;
		while (only("e").getStatus() == MailStatus.PENDING) {
			due(sender, at);
			attempts++;
			OutboxMail m = only("e");
			assertThat(m.getLastError()).isEqualTo("refused by the test");
			if (m.getStatus() == MailStatus.PENDING) {
				due(sender, m.getNextAttemptAt().minusSeconds(1));
				assertThat(mailer.calls).as("not before its time").isEqualTo(attempts);
				at = m.getNextAttemptAt();
			}
		}
		assertThat(attempts).isEqualTo(8);
		assertThat(Duration.between(start, at)).isBetween(Duration.ofHours(20), Duration.ofHours(26));
		assertThat(only("e").getStatus()).isEqualTo(MailStatus.FAILED);
		assertThat(only("e").getHtml()).isNull();
		assertThat(accounts.isEmailUndeliverable(amina.getEmail())).isFalse();
	}

	@Test
	void aMailTriedAgainLeavesOnceTheServerIsBack() {
		mails.write(amina, mail("e"));
		mailer.failure = MailFailure.Kind.TRY_LATER;
		assertThat(due(sender, now)).isZero();
		mailer.failure = null;
		assertThat(due(sender, now.plus(Duration.ofMinutes(1)))).isEqualTo(1);
		assertThat(only("e").getStatus()).isEqualTo(MailStatus.SENT);
		assertThat(only("e").getLastError()).isNull();
	}

	@Test
	void aServerThatIsAwayIsLeftAloneForAFewMinutes() {
		mails.write(amina, mail("a"));
		mails.write(amina, mail("b"));
		mailer.failure = MailFailure.Kind.SERVER_UNAVAILABLE;
		due(sender, now);
		assertThat(mailer.calls).as("the other mails would fail too").isEqualTo(1);
		mailer.failure = null;
		assertThat(due(sender, now.plus(Duration.ofMinutes(4)))).isZero();
		assertThat(due(sender, now.plus(Duration.ofMinutes(5)))).isEqualTo(2);
	}

	/** Gmail's daily limit can last a whole day: a mail must outlive it, and not wait for ever. */
	@Test
	void waitingForTheServerUsesNoAttemptButEndsAfterTwoDays() {
		mails.write(amina, mail("limit"));
		mails.write(amina, mail("lost"));
		mailer.failure = MailFailure.Kind.SERVER_UNAVAILABLE;
		for (Instant at = now; at.isBefore(now.plus(Duration.ofHours(25))); at = at.plus(Duration.ofMinutes(30))) {
			due(sender, at);
		}
		assertThat(mailer.calls).isGreaterThan(20);
		assertThat(only("limit").getAttempts()).isZero();
		assertThat(only("limit").getHtml()).isNotNull();
		assertThat(only("lost").getStatus()).isEqualTo(MailStatus.PENDING);

		Instant late = now.plus(Duration.ofDays(2));
		due(sender, late);
		due(sender, late.plus(Duration.ofMinutes(5)));
		assertThat(only("limit").getStatus()).isEqualTo(MailStatus.FAILED);
		assertThat(only("lost").getStatus()).isEqualTo(MailStatus.FAILED);
	}

	/** A round can last: the time is read again before each mail. */
	@Test
	void aLinkThatExpiresDuringTheRoundIsNotSent() {
		mails.write(amina, mail("first"));
		mails.write(amina, mail("link").expiringAt(now.plusSeconds(90)));
		Clock slow = new Clock() {
			Instant at = now;

			@Override
			public Instant instant() {
				Instant read = at;
				at = at.plusSeconds(60);
				return read;
			}

			@Override
			public ZoneOffset getZone() {
				return ZoneOffset.UTC;
			}

			@Override
			public Clock withZone(ZoneId zone) {
				return this;
			}
		};
		assertThat(sender.sendDue(slow)).isEqualTo(1);
		assertThat(only("link").getStatus()).isEqualTo(MailStatus.EXPIRED);
	}

	/** The database fails just after the server took the mail: it is not sent again a minute later. */
	@Test
	void aMailThatLeftIsNotTriedAgainAtOnce() {
		mails.write(amina, mail("e"));
		mongo.getDb().runCommand(new Document("collMod", Collections.MAIL_OUTBOX).append("validator",
				new Document("status", new Document("$ne", "SENT"))));
		assertThatThrownBy(() -> due(sender, now)).isInstanceOf(RuntimeException.class);
		assertThat(mailer.sent).hasSize(1);
		assertThat(due(sender, now.plus(Duration.ofMinutes(5)))).isZero();
		assertThat(mailer.sent).hasSize(1);
	}

	@Test
	void anAddressThatDoesNotExistIsMarkedAndGetsNothingMore() {
		mails.write(amina, mail("a"));
		mailer.failure = MailFailure.Kind.ADDRESS_REFUSED;
		due(sender, now);
		assertThat(only("a").getStatus()).isEqualTo(MailStatus.FAILED);
		User marked = accounts.requireById(amina.getId());
		assertThat(marked.getEmailUndeliverableAt()).isEqualTo(now);
		assertThat(marked.getEmailUndeliverableReason()).isEqualTo(UndeliverableReason.ADDRESS_REFUSED);

		mailer.failure = null;
		mails.write(amina, mail("b"));
		assertThat(due(sender, now.plusSeconds(60))).isZero();
		assertThat(only("b").getStatus()).isEqualTo(MailStatus.SUPPRESSED);
		assertThat(mailer.calls).isEqualTo(1);

		accounts.clearEmailUndeliverable(amina.getId());
		mails.write(amina, mail("c"));
		assertThat(due(sender, now.plusSeconds(120))).isEqualTo(1);
	}

	@Test
	void aNewAddressStartsWithoutTheMark() {
		accounts.markEmailUndeliverable(amina.getEmail(), UndeliverableReason.ADDRESS_REFUSED, now);
		User marked = accounts.requireById(amina.getId());
		marked.setEmail(" " + marked.getEmail().toUpperCase());
		assertThat(marked.getEmailUndeliverableAt()).as("the same address").isEqualTo(now);
		marked.setEmail("other@example.test");
		users.save(marked);
		assertThat(accounts.isEmailUndeliverable("other@example.test")).isFalse();
	}

	@Test
	void aMailThatCameTooLateIsNotSent() {
		mails.write(amina, mail("e").expiringAt(now));
		mails.write(amina, mail("f").expiringAt(now.plusSeconds(1)));
		assertThat(due(sender, now)).isEqualTo(1);
		assertThat(only("e").getStatus()).isEqualTo(MailStatus.EXPIRED);
		assertThat(only("e").getHtml()).isNull();
		assertThat(only("f").getStatus()).isEqualTo(MailStatus.SENT);
	}

	@Test
	void aPreviewWritesOnlyToItsList() {
		MailSender preview = sender("preview", List.of("Owner@Example.test", "@team.test"));
		for (String to : List.of("owner@example.test", "dev@team.test", "stranger@example.test", "x@notteam.test")) {
			mails.write(MailRecipient.address(to, MailLanguage.FR), mail("e"));
		}
		assertThat(due(preview, now)).isEqualTo(2);
		assertThat(mailer.sent).extracting(OutgoingMail::to).containsExactlyInAnyOrder("owner@example.test",
				"dev@team.test");
		assertThat(mails.ofEvent("e")).filteredOn(m -> m.getStatus() == MailStatus.HELD)
			.extracting(OutboxMail::getRecipient).containsExactlyInAnyOrder("stranger@example.test", "x@notteam.test");
		assertThat(mails.ofEvent("e")).filteredOn(m -> m.getStatus() == MailStatus.HELD)
			.allSatisfy(m -> assertThat(m.getHtml()).as("kept, to be read").isNotBlank());
	}

	@Test
	void anEmptyListKeepsEverythingInAPreviewAndLimitsNothingElsewhere() {
		mails.write(amina, mail("e"));
		assertThat(due(sender("preview", List.of()), now)).isZero();
		assertThat(only("e").getStatus()).isEqualTo(MailStatus.HELD);
		mails.write(amina, mail("f"));
		assertThat(due(sender("production", List.of("nobody@example.test")), now)).isEqualTo(1);
	}

	/** A sender that stops half-way: the mail is not lost, and not taken by another one meanwhile. */
	@Test
	void aMailWhoseSenderStoppedIsTakenAgainAfterItsLease() {
		mails.write(amina, mail("e"));
		MailSender stopping = new MailSender(mongo, m -> {
			assertThat(due(sender, now)).as("another sender, while this one sends").isZero();
			throw new StackOverflowError("the process stops");
		}, accounts, new AppProperties("test"), props);
		assertThatThrownBy(() -> due(stopping, now)).isInstanceOf(StackOverflowError.class);
		assertThat(due(sender, now.plus(Duration.ofMinutes(29)))).isZero();
		assertThat(due(sender, now.plus(Duration.ofMinutes(30)))).isEqualTo(1);
	}

	@Test
	void aClosedAccountLeavesNoMailAndASuspendedOneKeepsThem() {
		User other = user(Role.CLIENT);
		mails.write(amina, mail("e"));
		mails.write(other, mail("e"));
		accounts.suspend(other.getId(), null);
		accounts.closeAndAnonymise(amina.getId());
		assertThat(mails.ofEvent("e")).extracting(OutboxMail::getRecipientUserId).containsExactly(other.getId());
	}

	@Test
	void recordsAreDeletedAfterNinetyDays() {
		Document ttl = mongo.getCollection(Collections.MAIL_OUTBOX).listIndexes().into(new ArrayList<>()).stream()
			.filter(i -> i.getString("name").equals("finishedAt_ttl")).findFirst().orElseThrow();
		assertThat(((Number) ttl.get("expireAfterSeconds")).longValue()).isEqualTo(Duration.ofDays(90).toSeconds());
	}
}
