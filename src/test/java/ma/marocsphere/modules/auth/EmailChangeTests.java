package ma.marocsphere.modules.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.jayway.jsonpath.JsonPath;
import ma.marocsphere.TestcontainersConfiguration;
import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.database.Collections;
import ma.marocsphere.modules.auth.models.EmailChange;
import ma.marocsphere.modules.auth.models.PasswordReset;
import ma.marocsphere.modules.mail.models.MailTemplate;
import ma.marocsphere.modules.mail.models.OutboxMail;
import ma.marocsphere.modules.users.models.UndeliverableReason;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.services.UserService;
import ma.marocsphere.support.ApiTest;
import ma.marocsphere.support.Mailbox;
import ma.marocsphere.support.MovingClock;
import ma.marocsphere.support.TestUsers;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.mapping.event.AbstractMongoEventListener;
import org.springframework.data.mongodb.core.mapping.event.BeforeSaveEvent;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.ResultActions;

/** The change of an account's address, from the request to the link (launch plan P1.5, D-86). */
@Import({ TestcontainersConfiguration.class, MovingClock.Config.class })
class EmailChangeTests extends ApiTest {

	static final String EMAIL = "/api/account/email";

	static final String WAITING = "/api/account/email/change";

	static final String NEW = "new-address@example.test";

	static final String NEW_PASSWORD = "a-brand-new-password";

	@Autowired
	MovingClock clock;

	@Autowired
	UserService accounts;

	@Autowired
	ConfigurableApplicationContext context;

	@BeforeEach
	void now() {
		clock.reset();
	}

	ResultActions ask(User who, String newEmail, String password) throws Exception {
		return postAs(who, EMAIL, "{\"newEmail\":\"%s\",\"currentPassword\":\"%s\"}".formatted(newEmail, password));
	}

	ResultActions ask(User who, String newEmail) throws Exception {
		return ask(who, newEmail, TestUsers.PASSWORD);
	}

	ResultActions use(User who, String token) throws Exception {
		return postAs(who, EMAIL + "/confirm", "{\"token\":\"%s\"}".formatted(token));
	}

	ResultActions login(String email, String password) throws Exception {
		return postAs(null, "/api/auth/login", "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password));
	}

	List<OutboxMail> mails(MailTemplate template) {
		return mongo.findAll(OutboxMail.class).stream().filter(m -> m.getTemplate() == template).toList();
	}

	String linkSentTo(String address) {
		OutboxMail mail = mails(MailTemplate.EMAIL_CHANGE).stream()
			.filter(m -> m.getRecipient().equals(address))
			.findFirst()
			.orElseThrow();
		Matcher link = Pattern.compile("/change-email#token=([A-Za-z0-9_-]+)").matcher(mail.getText());
		assertThat(link.find()).as("the link in the mail").isTrue();
		return link.group(1);
	}

	String emailOf(User who) {
		return users.findById(who.getId()).orElseThrow().getEmail();
	}

	/** A session opened after the password changed: the ones before are refused. */
	String sessionWithNewPassword(User who) {
		User now = users.findById(who.getId()).orElseThrow();
		return "Bearer " + jwt.issue(now.getId(), now.getRole(), now.getPasswordChangedAt()).value();
	}

	static void refused(ResultActions answer) throws Exception {
		answer.andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value("AUTH_EMAIL_LINK_INVALID"));
	}

	static void taken(ResultActions answer) throws Exception {
		answer.andExpect(status().isConflict()).andExpect(jsonPath("$.error.code").value("AUTH_EMAIL_TAKEN"));
	}

	static void nothingWaits(ResultActions answer) throws Exception {
		answer.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.newEmail").isEmpty())
			.andExpect(jsonPath("$.data.askedAt").isEmpty())
			.andExpect(jsonPath("$.data.expiresAt").isEmpty());
	}

	/** What calls made at the same moment answer: the error code, or "OK". */
	static List<String> together(List<Callable<ResultActions>> calls) throws Exception {
		List<String> answers = new ArrayList<>();
		try (ExecutorService devices = Executors.newFixedThreadPool(calls.size())) {
			for (Future<ResultActions> answer : devices.invokeAll(calls)) {
				MockHttpServletResponse response = answer.get().andReturn().getResponse();
				answers.add(response.getStatus() == 200 ? "OK"
						: JsonPath.read(response.getContentAsString(), "$.error.code"));
			}
		}
		return answers;
	}

	@ParameterizedTest
	@CsvSource({ "CLIENT, https://www.example.test", "ARTISAN, https://partner.example.test",
			"GUIDE, https://partner.example.test", "SUPPORT, https://admin.example.test",
			"ADMIN_DATA, https://admin.example.test", "ADMIN, https://admin.example.test",
			"SUPER_ADMIN, https://admin.example.test", "DEVELOPER, https://admin.example.test" })
	void theAddressChangesOnlyAfterTheLink(Role role, String app) throws Exception {
		User person = user(role);
		String old = person.getEmail();
		String session = TestUsers.bearer(jwt, person);

		ask(person, "New-Address@Example.test").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.newEmail").value(NEW))
			.andExpect(jsonPath("$.data.askedAt").value(clock.instant().toString()))
			.andExpect(jsonPath("$.data.expiresAt").value(clock.instant().plus(Duration.ofHours(1)).toString()));
		assertThat(emailOf(person)).isEqualTo(old);
		login(NEW, TestUsers.PASSWORD).andExpect(status().isUnauthorized());
		getAs(person, WAITING).andExpect(jsonPath("$.data.newEmail").value(NEW));

		OutboxMail link = mails(MailTemplate.EMAIL_CHANGE).getFirst();
		assertThat(link.getRecipient()).isEqualTo(NEW);
		assertThat(link.getExpiresAt()).isEqualTo(clock.instant().plus(Duration.ofHours(1)));
		assertThat(link.getText()).contains(app + "/change-email#token=")
			.as("a mistyped address may be a stranger's: no name").contains("Hello,");

		use(person, linkSentTo(NEW)).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.id").value(person.getId()))
			.andExpect(jsonPath("$.data.email").value(NEW))
			.andExpect(jsonPath("$.data.emailVerifiedAt").value(clock.instant().toString()));

		call(get("/api/account/me"), session).andExpect(status().isOk()).andExpect(jsonPath("$.data.email").value(NEW));
		login(old, TestUsers.PASSWORD).andExpect(status().isUnauthorized());
		login(NEW, TestUsers.PASSWORD).andExpect(status().isOk());
		nothingWaits(getAs(person, WAITING));
	}

	@Test
	void theOldAddressIsToldTwiceWithoutTheNewOne() throws Exception {
		User person = user(Role.CLIENT);
		ask(person, NEW).andExpect(status().isOk());
		assertThat(Mailbox.of(mongo, person)).singleElement().satisfies(m -> {
			assertThat(m.getTemplate()).isEqualTo(MailTemplate.EMAIL_CHANGE_ASKED);
			assertThat(m.getText()).doesNotContain(NEW).contains("https://www.example.test/account/profile");
		});

		use(person, linkSentTo(NEW)).andExpect(status().isOk());
		assertThat(Mailbox.kinds(mongo, person)).containsExactlyInAnyOrder(MailTemplate.EMAIL_CHANGE_ASKED,
				MailTemplate.EMAIL_CHANGED);
		assertThat(mails(MailTemplate.EMAIL_CHANGED).getFirst().getText()).doesNotContain(NEW);
	}

	@Test
	void anAddressNeverConfirmedIsNotTold() throws Exception {
		User person = user(Role.CLIENT);
		person.setEmailVerifiedAt(null);
		users.save(person);
		ask(person, NEW).andExpect(status().isOk());
		use(person, linkSentTo(NEW)).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.emailVerifiedAt").isNotEmpty());
		assertThat(Mailbox.of(mongo, person)).isEmpty();
	}

	@Test
	void anAddressThatDoesNotExistIsNotToldAndItsMarkGoes() throws Exception {
		User person = user(Role.CLIENT);
		accounts.markEmailUndeliverable(person.getEmail(), UndeliverableReason.ADDRESS_REFUSED, clock.instant());
		ask(person, NEW).andExpect(status().isOk());
		use(person, linkSentTo(NEW)).andExpect(status().isOk());
		assertThat(Mailbox.of(mongo, person)).isEmpty();
		assertThat(users.findById(person.getId()).orElseThrow().getEmailUndeliverableAt()).isNull();
	}

	@Test
	void aTakenAddressIsRefusedAndItsOwnerGetsNoMail() throws Exception {
		User person = user(Role.CLIENT);
		User other = user(Role.ARTISAN);
		taken(ask(person, other.getEmail().toUpperCase()));
		assertThat(mongo.findAll(OutboxMail.class)).isEmpty();
		nothingWaits(getAs(person, WAITING));
	}

	@Test
	void anAddressTakenMeanwhileIsRefusedByTheLink() throws Exception {
		User person = user(Role.CLIENT);
		String old = person.getEmail();
		ask(person, NEW).andExpect(status().isOk());
		User faster = user(Role.CLIENT);
		faster.setEmail(NEW);
		users.save(faster);

		taken(use(person, linkSentTo(NEW)));
		assertThat(emailOf(person)).isEqualTo(old);
		assertThat(mails(MailTemplate.EMAIL_CHANGED)).isEmpty();
	}

	@Test
	void ofTwoAccountsWaitingForOneAddressOneGetsIt() throws Exception {
		User amina = user(Role.CLIENT);
		User karim = user(Role.GUIDE);
		ask(amina, NEW).andExpect(status().isOk());
		String hers = linkSentTo(NEW);
		Mailbox.empty(mongo);
		ask(karim, NEW).andExpect(status().isOk());
		String his = linkSentTo(NEW);

		assertThat(together(List.of(() -> use(amina, hers), () -> use(karim, his))))
			.containsExactlyInAnyOrder("OK", "AUTH_EMAIL_TAKEN");
		assertThat(List.of(emailOf(amina), emailOf(karim))).containsOnlyOnce(NEW);
	}

	@Test
	void usedTwiceAtTheSameMomentItWorksOnce() throws Exception {
		User person = user(Role.CLIENT);
		ask(person, NEW).andExpect(status().isOk());
		String token = linkSentTo(NEW);
		assertThat(together(List.of(() -> use(person, token), () -> use(person, token), () -> use(person, token))))
			.containsExactlyInAnyOrder("OK", "AUTH_EMAIL_LINK_INVALID", "AUTH_EMAIL_LINK_INVALID");
		assertThat(mails(MailTemplate.EMAIL_CHANGED)).hasSize(1);
		assertThat(emailOf(person)).isEqualTo(NEW);
	}

	@Test
	void aWrongPasswordIsRefusedBeforeAnythingIsSaidOfTheAddress() throws Exception {
		User person = user(Role.CLIENT);
		User other = user(Role.CLIENT);
		for (String address : List.of(NEW, other.getEmail(), person.getEmail())) {
			ask(person, address, "not-the-password").andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error.code").value("AUTH_WRONG_PASSWORD"));
		}
		assertThat(mongo.findAll(OutboxMail.class)).isEmpty();
		nothingWaits(getAs(person, WAITING));
	}

	@Test
	void theAddressTheAccountHasIsRefused() throws Exception {
		User person = user(Role.CLIENT);
		ask(person, person.getEmail().toUpperCase()).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("EMAIL_UNCHANGED"));
	}

	@ParameterizedTest
	@ValueSource(strings = { "", "not-an-address", "two@example.test,three@example.test" })
	void whatIsNotAnAddressIsRefused(String address) throws Exception {
		ask(user(Role.CLIENT), address).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"))
			.andExpect(jsonPath("$.error.details.fields.newEmail").isNotEmpty());
	}

	@Test
	void onlyTheNewestLinkWorks() throws Exception {
		User person = user(Role.CLIENT);
		ask(person, "mistyped@example.test").andExpect(status().isOk());
		String first = linkSentTo("mistyped@example.test");
		ask(person, NEW).andExpect(status().isOk());

		assertThat(mails(MailTemplate.EMAIL_CHANGE)).as("the first mail had not left yet: it does not leave")
			.singleElement()
			.satisfies(m -> assertThat(m.getRecipient()).isEqualTo(NEW));
		refused(use(person, first));
		use(person, linkSentTo(NEW)).andExpect(status().isOk());
	}

	@Test
	void theLinkWorksForOneHour() throws Exception {
		User person = user(Role.CLIENT);
		ask(person, NEW).andExpect(status().isOk());
		clock.forward(Duration.ofHours(1));
		refused(use(person, linkSentTo(NEW)));
		nothingWaits(getAs(person, WAITING));
		assertThat(emailOf(person)).isNotEqualTo(NEW);
	}

	@Test
	void theLinkIsForTheAccountThatAskedAndWorksOnce() throws Exception {
		User person = user(Role.CLIENT);
		ask(person, NEW).andExpect(status().isOk());
		String token = linkSentTo(NEW);

		use(null, token).andExpect(status().isUnauthorized());
		User stranger = user(Role.CLIENT);
		refused(use(stranger, token));
		assertThat(List.of(emailOf(person), emailOf(stranger))).doesNotContain(NEW);

		use(person, token).andExpect(status().isOk());
		refused(use(person, token));
	}

	@Test
	void aCancelledChangeIsOver() throws Exception {
		User person = user(Role.CLIENT);
		ask(person, NEW).andExpect(status().isOk());
		String token = linkSentTo(NEW);
		deleteAs(person, WAITING).andExpect(status().isOk());
		nothingWaits(getAs(person, WAITING));
		assertThat(mails(MailTemplate.EMAIL_CHANGE)).as("a mail that has not left does not leave").isEmpty();
		refused(use(person, token));
		deleteAs(person, WAITING).andExpect(status().isOk());
	}

	@Test
	void everyoneSeesAndCancelsTheirOwnChangeOnly() throws Exception {
		ask(null, NEW).andExpect(status().isUnauthorized());
		getAs(null, WAITING).andExpect(status().isUnauthorized());
		deleteAs(null, WAITING).andExpect(status().isUnauthorized());

		User person = user(Role.CLIENT);
		User other = user(Role.CLIENT);
		ask(person, NEW).andExpect(status().isOk());
		nothingWaits(getAs(other, WAITING));
		deleteAs(other, WAITING).andExpect(status().isOk());
		getAs(person, WAITING).andExpect(jsonPath("$.data.newEmail").value(NEW));
	}

	@Test
	void aNewPasswordCancelsTheChange() throws Exception {
		User person = user(Role.CLIENT);
		ask(person, NEW).andExpect(status().isOk());
		String token = linkSentTo(NEW);
		putAs(person, "/api/account/password", "{\"currentPassword\":\"%s\",\"newPassword\":\"%s\"}"
			.formatted(TestUsers.PASSWORD, NEW_PASSWORD)).andExpect(status().isOk());

		String session = sessionWithNewPassword(person);
		nothingWaits(call(get(WAITING), session));
		refused(call(withJson(post(EMAIL + "/confirm"), "{\"token\":\"%s\"}".formatted(token)), session));
		assertThat(mails(MailTemplate.EMAIL_CHANGE)).isEmpty();
	}

	/**
	 * Something that happens to the account while a request is half-way: it has read the account and is about to
	 * save this kind of document.
	 */
	void justBeforeSaving(Class<?> kind, Callable<?> meanwhile, Callable<?> request) throws Exception {
		AtomicBoolean first = new AtomicBoolean(true);
		CountDownLatch done = new CountDownLatch(1);
		AbstractMongoEventListener<Object> gate = new AbstractMongoEventListener<>() {
			@Override
			public void onBeforeSave(BeforeSaveEvent<Object> event) {
				if (kind.isInstance(event.getSource()) && first.getAndSet(false)) {
					// On another thread: this one is inside the request's transaction.
					try (ExecutorService other = Executors.newSingleThreadExecutor()) {
						other.submit(meanwhile).get(20, TimeUnit.SECONDS);
					}
					catch (Exception ex) {
						throw new IllegalStateException(ex);
					}
					done.countDown();
				}
			}
		};
		context.addApplicationListener(gate);
		try {
			request.call();
			assertThat(done.await(20, TimeUnit.SECONDS)).as("the other call ran half-way").isTrue();
		}
		finally {
			context.removeApplicationListener(gate);
		}
	}

	@Test
	void aChangeAskedWhileThePasswordIsReplacedIsNotSaved() throws Exception {
		User person = user(Role.CLIENT);
		justBeforeSaving(EmailChange.class,
				() -> putAs(person, "/api/account/password", "{\"currentPassword\":\"%s\",\"newPassword\":\"%s\"}"
					.formatted(TestUsers.PASSWORD, NEW_PASSWORD)).andExpect(status().isOk()),
				() -> ask(person, NEW).andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.error.code").value("AUTH_WRONG_PASSWORD")));
		assertThat(mongo.findAll(EmailChange.class)).isEmpty();
		assertThat(mails(MailTemplate.EMAIL_CHANGE)).isEmpty();
	}

	@Test
	void aChangeAskedWhileTheAccountClosesLeavesNothing() throws Exception {
		User person = user(Role.CLIENT);
		justBeforeSaving(EmailChange.class, () -> {
			accounts.closeAndAnonymise(person.getId());
			return null;
		}, () -> ask(person, NEW).andExpect(status().isBadRequest()));
		assertThat(mongo.findAll(EmailChange.class)).isEmpty();
		assertThat(mongo.findAll(OutboxMail.class)).isEmpty();
	}

	/** Somebody still reads the old mailbox: a reset link must not reach it at the moment of the change. */
	@Test
	void aResetLinkAskedWhileTheAddressChangesIsNotSent() throws Exception {
		User person = user(Role.CLIENT);
		ask(person, NEW).andExpect(status().isOk());
		String token = linkSentTo(NEW);
		justBeforeSaving(PasswordReset.class, () -> use(person, token).andExpect(status().isOk()),
				() -> postAs(null, "/api/auth/password-reset", "{\"email\":\"%s\"}".formatted(person.getEmail()))
					.andExpect(status().isOk()));
		await().during(Duration.ofSeconds(1)).atMost(Duration.ofSeconds(10)).untilAsserted(() -> {
			assertThat(mongo.findAll(PasswordReset.class)).isEmpty();
			assertThat(mails(MailTemplate.PASSWORD_RESET)).isEmpty();
		});
		assertThat(emailOf(person)).isEqualTo(NEW);
	}

	@Test
	void aPasswordChosenFromAResetLinkCancelsTheChange() throws Exception {
		User person = user(Role.CLIENT);
		ask(person, NEW).andExpect(status().isOk());
		postAs(null, "/api/auth/password-reset", "{\"email\":\"%s\"}".formatted(person.getEmail()))
			.andExpect(status().isOk());
		await().atMost(Duration.ofSeconds(10)).until(() -> mails(MailTemplate.PASSWORD_RESET).size() == 1);
		Matcher reset = Pattern.compile("#token=([A-Za-z0-9_-]+)")
			.matcher(mails(MailTemplate.PASSWORD_RESET).getFirst().getText());
		assertThat(reset.find()).isTrue();
		postAs(null, "/api/auth/password-reset/confirm",
				"{\"token\":\"%s\",\"newPassword\":\"%s\"}".formatted(reset.group(1), NEW_PASSWORD))
			.andExpect(status().isOk());
		assertThat(mongo.findAll(EmailChange.class)).isEmpty();
		assertThat(mails(MailTemplate.EMAIL_CHANGE)).isEmpty();
	}

	@Test
	void aResetLinkSentToTheOldAddressStopsWorking() throws Exception {
		User person = user(Role.CLIENT);
		postAs(null, "/api/auth/password-reset", "{\"email\":\"%s\"}".formatted(person.getEmail()))
			.andExpect(status().isOk());
		await().atMost(Duration.ofSeconds(10)).until(() -> mails(MailTemplate.PASSWORD_RESET).size() == 1);

		ask(person, NEW).andExpect(status().isOk());
		assertThat(mongo.findAll(PasswordReset.class)).as("asking changes nothing yet").hasSize(1);
		use(person, linkSentTo(NEW)).andExpect(status().isOk());
		assertThat(mongo.findAll(PasswordReset.class)).isEmpty();
		assertThat(mails(MailTemplate.PASSWORD_RESET)).as("its mail had not left yet").isEmpty();
	}

	@Test
	void aClosedAccountLeavesNoChange() throws Exception {
		User person = user(Role.CLIENT);
		ask(person, NEW).andExpect(status().isOk());
		accounts.suspend(person.getId(), null);
		assertThat(mongo.findAll(EmailChange.class)).as("a suspended one keeps it").hasSize(1);
		accounts.closeAndAnonymise(person.getId());
		assertThat(mongo.findAll(EmailChange.class)).isEmpty();
		assertThat(mongo.findAll(OutboxMail.class)).isEmpty();
	}

	@Test
	void theDatabaseKeepsNoTokenAndHasTheIndexes() throws Exception {
		User person = user(Role.CLIENT);
		ask(person, NEW).andExpect(status().isOk());
		assertThat(mongo.getCollection(Collections.EMAIL_CHANGES).find().map(Document::toJson)).singleElement()
			.asString()
			.doesNotContain(linkSentTo(NEW));
		assertThat(mongo.indexOps(Collections.EMAIL_CHANGES).getIndexInfo()).extracting("name")
			.contains("tokenHash_unique", "expiresAt_ttl");
	}

	@Test
	void fiveRequestsAnHourWrongPasswordsIncluded() throws Exception {
		User person = user(Role.CLIENT);
		for (int i = 0; i < 4; i++) {
			ask(person, NEW, "a-guess-" + i).andExpect(status().isBadRequest());
		}
		ask(person, NEW).andExpect(status().isOk());
		ask(person, NEW).andExpect(status().isTooManyRequests())
			.andExpect(jsonPath("$.error.code").value("RATE_LIMITED"));
		use(person, linkSentTo(NEW)).andExpect(status().isOk());
		clock.forward(Duration.ofHours(1));
		ask(person, "another@example.test").andExpect(status().isOk());
	}
}
