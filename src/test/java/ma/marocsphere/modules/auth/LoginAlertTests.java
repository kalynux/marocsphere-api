package ma.marocsphere.modules.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.List;

import ma.marocsphere.TestcontainersConfiguration;
import ma.marocsphere.core.auth.Role;
import ma.marocsphere.modules.mail.models.OutboxMail;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.models.UserStatus;
import ma.marocsphere.support.ApiTest;
import ma.marocsphere.support.MovingClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

/** The mail to the account's owner after many wrong passwords (launch plan P1.10, D-82). */
@Import({ TestcontainersConfiguration.class, MovingClock.Config.class })
class LoginAlertTests extends ApiTest {

	@Autowired
	MovingClock clock;

	@BeforeEach
	void now() {
		clock.reset();
	}

	/** Wrong passwords, each sent an hour after the one before: never during a wait. */
	void wrongEveryHour(String email, int times) throws Exception {
		for (int i = 0; i < times; i++) {
			mvc.perform(withJson(post("/api/auth/login"),
					"{\"email\":\"%s\",\"password\":\"wrong-password\"}".formatted(email)))
				.andExpect(status().isUnauthorized());
			clock.forward(Duration.ofHours(1));
		}
	}

	List<OutboxMail> mails() {
		return mongo.findAll(OutboxMail.class);
	}

	@Test
	void theOwnerIsToldAtTheTenthWrongPasswordAndOnceADayWhileItGoesOn() throws Exception {
		User nadia = user(Role.ARTISAN);
		wrongEveryHour(nadia.getEmail(), 9);
		assertThat(mails()).isEmpty();

		wrongEveryHour(nadia.getEmail(), 1);
		assertThat(mails()).singleElement().satisfies(m -> {
			assertThat(m.getRecipient()).isEqualTo(nadia.getEmail());
			assertThat(m.getRecipientUserId()).isEqualTo(nadia.getId());
			assertThat(m.getSubject()).isEqualTo("Someone is trying to sign in to your MarocSphere account");
			assertThat(m.getText()).contains("https://partner.example.test/profile").contains("10 ");
		});

		wrongEveryHour(nadia.getEmail(), 23);
		assertThat(mails()).as("within the same day").hasSize(1);
		wrongEveryHour(nadia.getEmail(), 1);
		assertThat(mails()).as("a day later, still going on").hasSize(2);
	}

	@Test
	void inTheLanguageOfTheAccountAndWithTheAppOfItsRole() throws Exception {
		User french = user(Role.CLIENT);
		french.setPreferredLanguage("fr");
		users.save(french);
		User arabic = user(Role.ADMIN);
		arabic.setPreferredLanguage("ar");
		users.save(arabic);

		wrongEveryHour(french.getEmail(), 10);
		wrongEveryHour(arabic.getEmail(), 10);

		assertThat(mails()).filteredOn(m -> m.getRecipientUserId().equals(french.getId())).singleElement()
			.satisfies(m -> {
				assertThat(m.getSubject()).isEqualTo("Quelqu’un essaie de se connecter à votre compte MarocSphere");
				assertThat(m.getText()).contains("Nous avons refusé 10 mots de passe")
					.contains("https://www.example.test/account/profile");
			});
		assertThat(mails()).filteredOn(m -> m.getRecipientUserId().equals(arabic.getId())).singleElement()
			.satisfies(m -> {
				assertThat(m.getSubject()).isEqualTo("شخص ما يحاول الدخول إلى حسابك في MarocSphere");
				assertThat(m.getText()).contains("وعددها \u206810\u2069").contains("https://admin.example.test/profile");
			});
	}

	@Test
	void nobodyElseGetsAMail() throws Exception {
		User suspended = user(Role.CLIENT);
		suspended.setStatus(UserStatus.SUSPENDED);
		users.save(suspended);
		wrongEveryHour(suspended.getEmail(), 10);
		wrongEveryHour("nobody@example.test", 10);
		assertThat(mails()).isEmpty();
	}
}
