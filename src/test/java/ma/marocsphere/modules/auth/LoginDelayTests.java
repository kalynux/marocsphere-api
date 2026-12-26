package ma.marocsphere.modules.auth;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;

import ma.marocsphere.TestcontainersConfiguration;
import ma.marocsphere.core.auth.Role;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.support.ApiTest;
import ma.marocsphere.support.MovingClock;
import ma.marocsphere.support.TestUsers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.ResultActions;

/** The wait after wrong passwords (launch plan P1.10, D-82). */
@Import({ TestcontainersConfiguration.class, MovingClock.Config.class })
class LoginDelayTests extends ApiTest {

	/** The owner's steps, from the 4th wrong password on: 60 minutes is the longest. */
	static final int[] WAITS_IN_MINUTES = { 1, 2, 4, 8, 15, 30, 60, 60 };

	@Autowired
	MovingClock clock;

	@BeforeEach
	void now() {
		clock.reset();
	}

	ResultActions login(String email, String password) throws Exception {
		return mvc.perform(withJson(post("/api/auth/login"),
				"{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password)));
	}

	void wrong(String email, int times) throws Exception {
		for (int i = 0; i < times; i++) {
			login(email, "wrong-password").andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.error.code").value("AUTH_INVALID_CREDENTIALS"));
		}
	}

	void refusedFor(String email, String password, long seconds) throws Exception {
		login(email, password).andExpect(status().isTooManyRequests())
			.andExpect(jsonPath("$.error.code").value("RATE_LIMITED"))
			.andExpect(jsonPath("$.error.details.retryAfterSeconds").value(seconds))
			.andExpect(header().string("Retry-After", Long.toString(seconds)));
	}

	/** The steps, for a real account and for an address nobody has: the answers are the same. */
	void waitsGrow(String email) throws Exception {
		wrong(email, 3);
		for (int minutes : WAITS_IN_MINUTES) {
			wrong(email, 1);
			refusedFor(email, "wrong-password", minutes * 60L);
			clock.forward(Duration.ofMinutes(minutes).minusSeconds(1));
			refusedFor(email, "wrong-password", 1);
			clock.forward(Duration.ofSeconds(1));
		}
	}

	@Test
	void theWaitGrowsAfterThreeWrongPasswords() throws Exception {
		waitsGrow(user(Role.CLIENT).getEmail());
	}

	@Test
	void anAddressWithoutAccountIsAnsweredTheSame() throws Exception {
		waitsGrow("nobody@example.test");
	}

	@Test
	void duringTheWaitTheRightPasswordIsRefusedTooThenItStartsAgainFromZero() throws Exception {
		User amina = user(Role.ARTISAN);
		wrong(amina.getEmail(), 4);
		refusedFor(amina.getEmail().toUpperCase(), TestUsers.PASSWORD, 60);

		clock.forward(Duration.ofMinutes(1));
		login(amina.getEmail(), TestUsers.PASSWORD).andExpect(status().isOk());
		wrong(amina.getEmail(), 3);
		login(amina.getEmail(), TestUsers.PASSWORD).andExpect(status().isOk());
	}

	@Test
	void onlyThatAccountWaits() throws Exception {
		wrong(user(Role.SUPER_ADMIN).getEmail(), 4);
		login(user(Role.SUPER_ADMIN).getEmail(), TestUsers.PASSWORD).andExpect(status().isOk());
	}

	@Test
	void aDayWithoutAWrongPasswordForgetsTheOldOnes() throws Exception {
		User amina = user(Role.CLIENT);
		wrong(amina.getEmail(), 3);
		clock.forward(Duration.ofHours(24));
		wrong(amina.getEmail(), 3);
		login(amina.getEmail(), TestUsers.PASSWORD).andExpect(status().isOk());
	}
}
