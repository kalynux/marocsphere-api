package ma.marocsphere.modules.auth;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import ma.marocsphere.TestcontainersConfiguration;
import ma.marocsphere.config.AuthCookieProperties;
import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.database.Collections;
import ma.marocsphere.modules.mail.models.MailTemplate;
import ma.marocsphere.modules.mail.models.OutboxMail;
import ma.marocsphere.modules.mail.services.MailSender;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.models.UserStatus;
import ma.marocsphere.modules.users.services.UserService;
import ma.marocsphere.support.ApiTest;
import ma.marocsphere.support.MovingClock;
import ma.marocsphere.support.TestUsers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.mapping.event.AbstractMongoEventListener;
import org.springframework.data.mongodb.core.mapping.event.BeforeSaveEvent;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.ResultActions;

/** The forgotten password, from the request to the new sign-in (launch plan P1.3, D-83). */
@Import({ TestcontainersConfiguration.class, MovingClock.Config.class })
class PasswordResetTests extends ApiTest {

	static final String NEW_PASSWORD = "a-brand-new-password";

	@Autowired
	MovingClock clock;

	@Autowired
	MailSender sender;

	@Autowired
	UserService userService;

	@Autowired
	ConfigurableApplicationContext context;

	@BeforeEach
	void now() {
		clock.reset();
	}

	ResultActions ask(String email) throws Exception {
		return postAs(null, "/api/auth/password-reset", "{\"email\":\"%s\"}".formatted(email));
	}

	ResultActions choose(String token, String password) throws Exception {
		return postAs(null, "/api/auth/password-reset/confirm",
				"{\"token\":\"%s\",\"newPassword\":\"%s\"}".formatted(token, password));
	}

	ResultActions login(String email, String password) throws Exception {
		return postAs(null, "/api/auth/login", "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password));
	}

	List<OutboxMail> mails(MailTemplate template) {
		return mongo.findAll(OutboxMail.class).stream().filter(m -> m.getTemplate() == template).toList();
	}

	/** Asks, and waits for the mail: it is written after the answer. */
	OutboxMail linkMailFor(User user) throws Exception {
		List<String> before = mails(MailTemplate.PASSWORD_RESET).stream().map(OutboxMail::getId).toList();
		ask(user.getEmail()).andExpect(status().isOk());
		return await().atMost(10, SECONDS).until(() -> mails(MailTemplate.PASSWORD_RESET).stream()
			.filter(m -> !before.contains(m.getId())).findFirst(), Optional::isPresent).orElseThrow();
	}

	static String tokenIn(OutboxMail mail) {
		Matcher link = Pattern.compile("/reset-password#token=([A-Za-z0-9_-]+)").matcher(mail.getText());
		assertThat(link.find()).as("the link in the mail").isTrue();
		return link.group(1);
	}

	@ParameterizedTest
	@CsvSource({ "CLIENT, https://www.example.test", "ARTISAN, https://partner.example.test",
			"GUIDE, https://partner.example.test", "SUPPORT, https://admin.example.test",
			"SUPER_ADMIN, https://admin.example.test" })
	void aPersonChoosesANewPasswordFromTheMail(Role role, String app) throws Exception {
		User person = user(role);
		String oldSession = TestUsers.bearer(jwt, person);

		OutboxMail mail = linkMailFor(person);
		assertThat(mail.getRecipient()).isEqualTo(person.getEmail());
		assertThat(mail.getText()).contains(app + "/reset-password#token=");

		choose(tokenIn(mail), NEW_PASSWORD).andExpect(status().isOk())
			.andExpect(jsonPath("$.success").value(true))
			.andExpect(cookie().doesNotExist(AuthCookieProperties.NAME));

		call(get("/api/account/me"), oldSession).andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("AUTH_TOKEN_REVOKED"));
		login(person.getEmail(), TestUsers.PASSWORD).andExpect(status().isUnauthorized());
		login(person.getEmail(), NEW_PASSWORD).andExpect(status().isOk());

		assertThat(mails(MailTemplate.PASSWORD_CHANGED)).singleElement().satisfies(m -> {
			assertThat(m.getRecipient()).isEqualTo(person.getEmail());
			assertThat(m.getText()).contains(app + "/login");
		});
	}

	@Test
	void choosingThePasswordFromTheMailConfirmsTheAddress() throws Exception {
		User amina = user(Role.CLIENT);
		amina.setEmailVerifiedAt(null);
		users.save(amina);
		choose(tokenIn(linkMailFor(amina)), NEW_PASSWORD).andExpect(status().isOk());
		assertThat(users.findById(amina.getId()).orElseThrow().getEmailVerifiedAt()).isEqualTo(clock.instant());
	}

	static void refused(ResultActions answer) throws Exception {
		answer.andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value("AUTH_RESET_LINK_INVALID"));
	}

	@Test
	void aLinkWorksOnce() throws Exception {
		User amina = user(Role.CLIENT);
		String token = tokenIn(linkMailFor(amina));
		choose(token, NEW_PASSWORD).andExpect(status().isOk());
		refused(choose(token, "yet-another-password"));
		login(amina.getEmail(), NEW_PASSWORD).andExpect(status().isOk());
	}

	@Test
	void usedTwiceAtTheSameMomentItWorksOnce() throws Exception {
		User amina = user(Role.CLIENT);
		String token = tokenIn(linkMailFor(amina));
		List<Callable<Integer>> uses = new ArrayList<>();
		for (int i = 0; i < 6; i++) {
			String password = "simultaneous-password-" + i;
			uses.add(() -> choose(token, password).andReturn().getResponse().getStatus());
		}
		List<Integer> answers = new ArrayList<>();
		try (ExecutorService devices = Executors.newFixedThreadPool(uses.size())) {
			for (Future<Integer> answer : devices.invokeAll(uses)) {
				answers.add(answer.get());
			}
		}
		assertThat(answers).containsOnly(200, 400).filteredOn(s -> s == 200).hasSize(1);
		assertThat(mails(MailTemplate.PASSWORD_CHANGED)).hasSize(1);
	}

	@Test
	void onlyTheNewestLinkWorks() throws Exception {
		User amina = user(Role.ARTISAN);
		String first = tokenIn(linkMailFor(amina));
		String second = tokenIn(linkMailFor(amina));
		assertThat(mails(MailTemplate.PASSWORD_RESET)).as("a mail that has not left yet with a dead link never leaves")
			.singleElement().satisfies(m -> assertThat(tokenIn(m)).isEqualTo(second));
		refused(choose(first, NEW_PASSWORD));
		login(amina.getEmail(), TestUsers.PASSWORD).andExpect(status().isOk());
		choose(second, NEW_PASSWORD).andExpect(status().isOk());
	}

	@Test
	void aLinkWorksForOneHour() throws Exception {
		User amina = user(Role.CLIENT);
		OutboxMail mail = linkMailFor(amina);
		assertThat(mail.getExpiresAt()).as("a mail that is late is not sent").isEqualTo(clock.instant().plus(Duration.ofHours(1)));
		clock.forward(Duration.ofHours(1));
		refused(choose(tokenIn(mail), NEW_PASSWORD));

		String late = tokenIn(linkMailFor(amina));
		clock.forward(Duration.ofMinutes(59));
		choose(late, NEW_PASSWORD).andExpect(status().isOk());
	}

	@Test
	void anInventedLinkIsRefused() throws Exception {
		refused(choose("not-a-token-of-ours", NEW_PASSWORD));
		postAs(null, "/api/auth/password-reset/confirm", "{}").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.token").exists())
			.andExpect(jsonPath("$.error.details.fields.newPassword").exists());
	}

	@Test
	void aPasswordThatIsTooShortLeavesTheLinkUsable() throws Exception {
		User amina = user(Role.CLIENT);
		String token = tokenIn(linkMailFor(amina));
		choose(token, "short").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.newPassword").exists());
		// 40 characters, 80 bytes: more than BCrypt reads.
		choose(token, "é".repeat(40)).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.newPassword").exists());
		choose(token, "8-chars!").andExpect(status().isOk());
	}

	@Test
	void staffNeedTwelveCharacters() throws Exception {
		User agent = user(Role.SUPPORT);
		String token = tokenIn(linkMailFor(agent));
		choose(token, "eleven-char").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"))
			.andExpect(jsonPath("$.error.details.fields.newPassword").value("A staff password is at least 12 characters"));
		choose(token, "twelve-chars").andExpect(status().isOk());
	}

	@Test
	void theAnswerNeverTellsWhetherAnAccountExists() throws Exception {
		User closed = user(Role.CLIENT);
		closed.setStatus(UserStatus.CLOSED);
		users.save(closed);
		User agency = user(Role.DMC);
		User amina = user(Role.CLIENT);

		String unknown = ask("nobody@example.test").andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
		ask(closed.getEmail()).andExpect(status().isOk()).andExpect(content().json(unknown, JsonCompareMode.STRICT));
		ask(agency.getEmail()).andExpect(status().isOk()).andExpect(content().json(unknown, JsonCompareMode.STRICT));
		ask(amina.getEmail().toUpperCase()).andExpect(status().isOk())
			.andExpect(content().json(unknown, JsonCompareMode.STRICT));

		await().atMost(10, SECONDS).until(() -> !mails(MailTemplate.PASSWORD_RESET).isEmpty());
		// A second more: a mail to one of the others would be written by then.
		await().during(1, SECONDS).atMost(3, SECONDS).untilAsserted(() -> assertThat(mails(MailTemplate.PASSWORD_RESET))
			.singleElement().satisfies(m -> assertThat(m.getRecipient()).isEqualTo(amina.getEmail())));
		ask("not-an-email").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.email").exists());
	}

	@Test
	void anAccountClosedMeanwhileCannotUseItsLink() throws Exception {
		User amina = user(Role.CLIENT);
		String token = tokenIn(linkMailFor(amina));
		User closed = users.findById(amina.getId()).orElseThrow();
		closed.setStatus(UserStatus.CLOSED);
		users.save(closed);
		refused(choose(token, NEW_PASSWORD));
	}

	@Test
	void aSuspendedPersonLearnsItWhenTheySignIn() throws Exception {
		User amina = user(Role.CLIENT);
		amina.setStatus(UserStatus.SUSPENDED);
		users.save(amina);
		choose(tokenIn(linkMailFor(amina)), NEW_PASSWORD).andExpect(status().isOk());
		login(amina.getEmail(), NEW_PASSWORD).andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("AUTH_ACCOUNT_SUSPENDED"));
	}

	@Test
	void theWaitAfterWrongPasswordsEndsWithTheReset() throws Exception {
		User amina = user(Role.CLIENT);
		for (int i = 0; i < 4; i++) {
			login(amina.getEmail(), "wrong-password").andExpect(status().isUnauthorized());
		}
		login(amina.getEmail(), TestUsers.PASSWORD).andExpect(status().isTooManyRequests());
		choose(tokenIn(linkMailFor(amina)), NEW_PASSWORD).andExpect(status().isOk());
		login(amina.getEmail(), NEW_PASSWORD).andExpect(status().isOk());
	}

	@Test
	void threeLinksAnHourForOneEmailWithOrWithoutAccount() throws Exception {
		User amina = user(Role.CLIENT);
		for (String email : List.of(amina.getEmail(), "nobody@example.test")) {
			for (int i = 0; i < 3; i++) {
				ask(email).andExpect(status().isOk());
			}
			clock.forward(Duration.ofMinutes(10));
			ask(email.toUpperCase()).andExpect(status().isTooManyRequests())
				.andExpect(jsonPath("$.error.code").value("RATE_LIMITED"))
				.andExpect(jsonPath("$.error.details.retryAfterSeconds").value(3000));
			clock.forward(Duration.ofMinutes(50));
			ask(email).andExpect(status().isOk());
		}
		await().atMost(10, SECONDS).until(() -> !mails(MailTemplate.PASSWORD_RESET).isEmpty());
	}

	@Test
	void theDatabaseNeverHoldsTheLinkOnceTheMailHasLeft() throws Exception {
		String token = tokenIn(linkMailFor(user(Role.CLIENT)));
		assertThat(mongo.getCollection(Collections.PASSWORD_RESETS).find()).singleElement()
			.satisfies(d -> assertThat(d.toJson()).doesNotContain(token));
		sender.sendDue(clock);
		assertThat(mongo.getCollection(Collections.MAIL_OUTBOX).find()).singleElement()
			.satisfies(d -> assertThat(d.toJson()).contains("SENT").doesNotContain(token));
		assertThat(mongo.getCollection(Collections.PASSWORD_RESETS).listIndexes())
			.anySatisfy(i -> assertThat(i.get("expireAfterSeconds")).isNotNull());
	}

	@Test
	void inTheLanguageOfTheAccount() throws Exception {
		User french = user(Role.CLIENT);
		french.setPreferredLanguage("fr");
		users.save(french);
		assertThat(linkMailFor(french).getSubject()).isEqualTo("Choisissez un nouveau mot de passe MarocSphere");
		User arabic = user(Role.GUIDE);
		arabic.setPreferredLanguage("ar");
		users.save(arabic);
		linkMailFor(arabic);
		assertThat(mails(MailTemplate.PASSWORD_RESET)).anySatisfy(m -> {
			assertThat(m.getRecipientUserId()).isEqualTo(arabic.getId());
			assertThat(m.getSubject()).isEqualTo("اختر كلمة مرور جديدة لحسابك في MarocSphere");
		});
	}

	/**
	 * A stolen session saves the profile while the owner resets the password: its write, based on what it read
	 * before the reset, must not bring the old password and the old sessions back.
	 */
	@Test
	void aProfileSavedAtTheSameMomentDoesNotUndoTheReset() throws Exception {
		User amina = user(Role.CLIENT);
		String token = tokenIn(linkMailFor(amina));
		String stolen = TestUsers.bearer(jwt, amina);
		betweenItsReadAndItsWrite(() -> choose(token, NEW_PASSWORD).andExpect(status().isOk()),
				() -> call(withJson(put("/api/account/me"), identity("Yasmine")), stolen).andExpect(status().isOk()));

		call(get("/api/account/me"), stolen).andExpect(status().isUnauthorized());
		login(amina.getEmail(), TestUsers.PASSWORD).andExpect(status().isUnauthorized());
		login(amina.getEmail(), NEW_PASSWORD).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.user.firstName").value("Yasmine"));
	}

	@Test
	void aSuspensionAtTheSameMomentAndTheResetBothStay() throws Exception {
		User amina = user(Role.CLIENT);
		String token = tokenIn(linkMailFor(amina));
		betweenItsReadAndItsWrite(() -> userService.suspend(amina.getId(), "Fraud"),
				() -> choose(token, NEW_PASSWORD).andExpect(status().isOk()));
		login(amina.getEmail(), NEW_PASSWORD).andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("AUTH_ACCOUNT_SUSPENDED"));

		User nadia = user(Role.ARTISAN);
		String hers = tokenIn(linkMailFor(nadia));
		betweenItsReadAndItsWrite(() -> choose(hers, NEW_PASSWORD).andExpect(status().isOk()),
				() -> userService.suspend(nadia.getId(), "Fraud"));
		login(nadia.getEmail(), NEW_PASSWORD).andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("AUTH_ACCOUNT_SUSPENDED"));
	}

	interface Step {

		void run() throws Exception;
	}

	/** Runs {@code outer}; once it has read the user and is about to write it, {@code inner} runs from start to end. */
	void betweenItsReadAndItsWrite(Step inner, Step outer) throws Exception {
		AtomicBoolean done = new AtomicBoolean();
		AbstractMongoEventListener<Object> gate = new AbstractMongoEventListener<>() {
			@Override
			public void onBeforeSave(BeforeSaveEvent<Object> event) {
				if (event.getSource() instanceof User && done.compareAndSet(false, true)) {
					try (ExecutorService other = Executors.newSingleThreadExecutor()) {
						other.submit(() -> {
							inner.run();
							return null;
						}).get(30, SECONDS);
					}
					catch (Exception ex) {
						throw new IllegalStateException("The other change failed", ex);
					}
				}
			}
		};
		context.addApplicationListener(gate);
		try {
			outer.run();
		}
		finally {
			context.removeApplicationListener(gate);
		}
		assertThat(done).as("the two changes met").isTrue();
	}

	/** From the profile too: the owner is told, and a link still waiting no longer works. */
	@Test
	void aChangeFromTheProfileTellsTheOwnerAndCancelsTheLink() throws Exception {
		User amina = user(Role.ARTISAN);
		String token = tokenIn(linkMailFor(amina));
		putAs(amina, "/api/account/password",
				"{\"currentPassword\":\"%s\",\"newPassword\":\"%s\"}".formatted(TestUsers.PASSWORD, NEW_PASSWORD))
			.andExpect(status().isOk());
		assertThat(mails(MailTemplate.PASSWORD_CHANGED)).singleElement().satisfies(m -> {
			assertThat(m.getRecipient()).isEqualTo(amina.getEmail());
			assertThat(m.getSubject()).isEqualTo("Your MarocSphere password was changed");
		});
		refused(choose(token, "yet-another-password"));
	}
}
