package ma.marocsphere.modules.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import ma.marocsphere.TestcontainersConfiguration;
import ma.marocsphere.config.AuthCookieProperties;
import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.database.Collections;
import ma.marocsphere.modules.auth.models.EmailVerification;
import ma.marocsphere.modules.mail.models.MailTemplate;
import ma.marocsphere.modules.mail.models.OutboxMail;
import ma.marocsphere.modules.users.models.UndeliverableReason;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.services.UserService;
import ma.marocsphere.support.ApiTest;
import ma.marocsphere.support.Mailbox;
import ma.marocsphere.support.MovingClock;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.ResultActions;

/** The confirmation of an address, from the sign-up to the link (launch plan P1.4, D-84). */
@Import({ TestcontainersConfiguration.class, MovingClock.Config.class })
class EmailVerificationTests extends ApiTest {

	static final String AGAIN = "/api/account/email-verification";

	@Autowired
	MovingClock clock;

	@Autowired
	UserService accounts;

	@BeforeEach
	void now() {
		clock.reset();
	}

	User signUp(Role role) throws Exception {
		String email = role.name().toLowerCase() + "@example.test";
		String details = role == Role.ARTISAN ? ",\"artisan\":{\"craftCategory\":\"Rugs\",\"city\":\"Fes\"}" : "";
		postAs(null, "/api/auth/register", """
				{"email":"%s","password":"a-good-password","firstName":"Hind","lastName":"Idrissi",
				 "preferredLanguage":"en","role":"%s"%s}""".formatted(email, role, details)).andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.user.emailVerifiedAt").isEmpty());
		return users.findByEmail(email).orElseThrow();
	}

	ResultActions confirm(String token) throws Exception {
		return postAs(null, "/api/auth/email-verification/confirm", "{\"token\":\"%s\"}".formatted(token));
	}

	List<OutboxMail> links(User who) {
		return Mailbox.of(mongo, who).stream().filter(m -> m.getTemplate() == MailTemplate.EMAIL_VERIFICATION).toList();
	}

	static String tokenIn(OutboxMail mail) {
		Matcher link = Pattern.compile("/verify-email#token=([A-Za-z0-9_-]+)").matcher(mail.getText());
		assertThat(link.find()).as("the link in the mail").isTrue();
		return link.group(1);
	}

	boolean verified(User who) {
		return users.findById(who.getId()).orElseThrow().getEmailVerifiedAt() != null;
	}

	static void refused(ResultActions answer) throws Exception {
		answer.andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value("AUTH_EMAIL_LINK_INVALID"));
	}

	@ParameterizedTest
	@CsvSource({ "CLIENT, https://www.example.test", "ARTISAN, https://partner.example.test",
			"GUIDE, https://partner.example.test" })
	void aNewAccountConfirmsItsAddressFromTheMail(Role role, String app) throws Exception {
		User person = signUp(role);
		OutboxMail mail = links(person).getFirst();
		assertThat(links(person)).hasSize(1);
		assertThat(mail.getText()).contains(app + "/verify-email#token=");
		assertThat(mail.getExpiresAt()).isEqualTo(clock.instant().plus(Duration.ofHours(48)));

		confirm(tokenIn(mail)).andExpect(status().isOk())
			.andExpect(cookie().doesNotExist(AuthCookieProperties.NAME));

		getAs(person, "/api/account/me").andExpect(jsonPath("$.data.emailVerifiedAt").value(clock.instant().toString()));
	}

	@Test
	void theLinkOpenedTwiceStaysGood() throws Exception {
		User person = signUp(Role.CLIENT);
		String token = tokenIn(links(person).getFirst());
		confirm(token).andExpect(status().isOk());
		clock.forward(Duration.ofHours(1));
		confirm(token).andExpect(status().isOk());
		assertThat(users.findById(person.getId()).orElseThrow().getEmailVerifiedAt())
			.as("the first date is kept").isEqualTo(clock.instant().minus(Duration.ofHours(1)));
	}

	@Test
	void everyLinkWorksUntilItsOwnEnd() throws Exception {
		User person = signUp(Role.CLIENT);
		String first = tokenIn(links(person).getFirst());
		clock.forward(Duration.ofHours(47));
		postAs(person, AGAIN, null).andExpect(status().isOk()).andExpect(jsonPath("$.data.emailVerifiedAt").isEmpty());
		assertThat(links(person)).hasSize(2);
		String second = links(person).stream().map(EmailVerificationTests::tokenIn).filter(t -> !t.equals(first))
			.findFirst().orElseThrow();

		clock.forward(Duration.ofHours(1));
		refused(confirm(first));
		assertThat(verified(person)).isFalse();
		confirm(second).andExpect(status().isOk());
		assertThat(verified(person)).isTrue();
	}

	@Test
	void anEarlierLinkStillWorksAfterANewOne() throws Exception {
		User person = signUp(Role.CLIENT);
		String first = tokenIn(links(person).getFirst());
		postAs(person, AGAIN, null).andExpect(status().isOk());
		confirm(first).andExpect(status().isOk());
		assertThat(verified(person)).isTrue();
	}

	@Test
	void anInventedOrEmptyLinkIsRefused() throws Exception {
		refused(confirm("not-a-token-of-ours"));
		confirm("").andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
	}

	@Test
	void aLinkProvesOnlyTheAddressItWasSentTo() throws Exception {
		User person = signUp(Role.CLIENT);
		String token = tokenIn(links(person).getFirst());
		confirm(token).andExpect(status().isOk());
		User moved = users.findById(person.getId()).orElseThrow();
		moved.setEmail("another@example.test");
		users.save(moved);
		assertThat(verified(person)).as("a new address starts unconfirmed").isFalse();
		refused(confirm(token));
		assertThat(verified(person)).isFalse();
	}

	@Test
	void theDatabaseKeepsNoToken() throws Exception {
		User person = signUp(Role.CLIENT);
		String token = tokenIn(links(person).getFirst());
		assertThat(mongo.getCollection(Collections.EMAIL_VERIFICATIONS).find().map(Document::toJson))
			.singleElement().asString().doesNotContain(token);
	}

	@Test
	void sendAgainIsForTheAccountItself() throws Exception {
		postAs(null, AGAIN, null).andExpect(status().isUnauthorized());
		User confirmed = user(Role.CLIENT);
		postAs(confirmed, AGAIN, null).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.emailVerifiedAt").isNotEmpty());
		assertThat(links(confirmed)).isEmpty();
	}

	@Test
	void anAddressThatDoesNotExistIsSaidSo() throws Exception {
		User person = signUp(Role.CLIENT);
		accounts.markEmailUndeliverable(person.getEmail(), UndeliverableReason.ADDRESS_REFUSED, clock.instant());
		postAs(person, AGAIN, null).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("EMAIL_UNDELIVERABLE"));
		assertThat(links(person)).hasSize(1);
	}

	@Test
	void threeMailsAnHourAtMost() throws Exception {
		User person = signUp(Role.CLIENT);
		for (int i = 0; i < 3; i++) {
			postAs(person, AGAIN, null).andExpect(status().isOk());
		}
		postAs(person, AGAIN, null).andExpect(status().isTooManyRequests())
			.andExpect(jsonPath("$.error.code").value("RATE_LIMITED"));
		assertThat(links(person)).hasSize(4);
		clock.forward(Duration.ofHours(1));
		postAs(person, AGAIN, null).andExpect(status().isOk());
	}

	@Test
	void aClosedAccountLeavesNoLink() throws Exception {
		User person = signUp(Role.CLIENT);
		String token = tokenIn(links(person).getFirst());
		accounts.suspend(person.getId(), null);
		assertThat(mongo.findAll(EmailVerification.class)).as("a suspended one keeps it").hasSize(1);
		accounts.closeAndAnonymise(person.getId());
		assertThat(mongo.findAll(EmailVerification.class)).isEmpty();
		refused(confirm(token));
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|', quoteCharacter = '`', textBlock = """
			clients  |
			artisans | ,"profile":{"craftCategory":"Rugs","city":"Fes"}
			guides   | ,"profile":{"city":"Fes","languages":["fr"],"available":true}
			""")
	void anAccountCreatedByStaffGetsTheLinkToo(String kind, String profile) throws Exception {
		User admin = user(Role.SUPER_ADMIN);
		postAs(admin, "/api/admin/" + kind, "{\"account\":" + newAccount("made@example.test")
				+ (profile == null ? "" : profile) + "}")
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.account.emailVerifiedAt").isEmpty());
		User made = users.findByEmail("made@example.test").orElseThrow();
		confirm(tokenIn(links(made).getFirst())).andExpect(status().isOk());
		assertThat(verified(made)).isTrue();
	}

	@Test
	void aStaffAccountIsConfirmedAtItsCreationAndATravelAgencyGetsNoLink() throws Exception {
		User admin = user(Role.SUPER_ADMIN);
		postAs(admin, "/api/admin/staff", "{\"role\":\"ADMIN\",\"account\":" + newAccount("staff@example.test") + "}")
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.account.emailVerifiedAt").isNotEmpty());
		assertThat(links(users.findByEmail("staff@example.test").orElseThrow())).isEmpty();

		postAs(admin, "/api/admin/dmcs", """
				{"profile":{"companyName":"Atlas Journeys","coverageArea":"Marrakech"},"account":{"email":"dmc@example.test",
				 "firstName":"Karim","lastName":"Alaoui"}}""").andExpect(status().isCreated());
		assertThat(links(users.findByEmail("dmc@example.test").orElseThrow())).isEmpty();
	}

	@Test
	void theFirstAdminFromTheServerIsConfirmed() {
		accounts.createMainAdmin("owner@example.test", "a-long-enough-password");
		assertThat(users.findByEmail("owner@example.test").orElseThrow().getEmailVerifiedAt()).isNotNull();
	}
}
