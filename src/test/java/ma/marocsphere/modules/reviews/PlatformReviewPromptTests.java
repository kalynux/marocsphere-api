package ma.marocsphere.modules.reviews;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;

import ma.marocsphere.TestcontainersConfiguration;
import ma.marocsphere.core.auth.Role;
import ma.marocsphere.modules.clients.models.Client;
import ma.marocsphere.modules.orders.OrderApiTest;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.services.UserService;
import ma.marocsphere.support.MovingClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

/** When a client is asked to review MarocSphere (P2.7, D-89). After a session: {@link ReviewTests}. */
@Import({ TestcontainersConfiguration.class, MovingClock.Config.class })
class PlatformReviewPromptTests extends OrderApiTest {

	static final String PROMPT = "/api/client/platform-review/prompt";

	static final String LATER = PROMPT + "/later";

	static final String REVIEW = "/api/account/platform-review";

	@Autowired
	MovingClock clock;

	@Autowired
	UserService userService;

	@BeforeEach
	void clockAtNow() {
		clock.reset();
	}

	void asked(boolean expected) throws Exception {
		getAs(client, PROMPT).andExpect(status().isOk()).andExpect(jsonPath("$.data.ask").value(expected));
	}

	@Test
	void aClientIsAskedOnlyOnceAnOrderIsDelivered() throws Exception {
		asked(false);
		var order = potterOrder(paidOrders());
		asked(false);
		order = ship(order);
		asked(false);
		deliver(order);
		asked(true);

		User newcomer = user(Role.CLIENT);
		clients.save(new Client(newcomer.getId()));
		getAs(newcomer, PROMPT).andExpect(status().isOk()).andExpect(jsonPath("$.data.ask").value(false));
	}

	@Test
	void laterIsRespectedForFourteenDaysHoweverOftenItIsSaid() throws Exception {
		deliver(ship(potterOrder(paidOrders())));
		for (int i = 0; i < 4; i++) {
			asked(true);
			postAs(client, LATER, null).andExpect(status().isOk()).andExpect(jsonPath("$.data").value(nullValue()));
			asked(false);
			clock.forward(Duration.ofDays(14).minusSeconds(1));
			asked(false);
			clock.forward(Duration.ofSeconds(1));
		}
		asked(true);
	}

	@Test
	void whoWroteAReviewIsNotAskedWhateverStaffDecide() throws Exception {
		deliver(ship(potterOrder(paidOrders())));
		String id = read(postAs(client, REVIEW, "{\"rating\":2,\"comment\":\"Bof\"}").andExpect(status().isCreated()),
				"$.data.id");
		asked(false);
		postAs(user(Role.ADMIN), "/api/admin/platform-reviews/" + id + "/reject", "{}").andExpect(status().isOk());
		clock.forward(Duration.ofDays(60));
		asked(false);
	}

	@Test
	void aDeletedReviewCountsAsLaterWhoeverDeletesIt() throws Exception {
		deliver(ship(potterOrder(paidOrders())));
		postAs(client, REVIEW, "{\"rating\":5,\"comment\":\"Super\"}").andExpect(status().isCreated());
		clock.forward(Duration.ofDays(60));
		deleteAs(client, REVIEW).andExpect(status().isOk());
		asked(false);
		clock.forward(Duration.ofDays(14));
		asked(true);

		String id = read(postAs(client, REVIEW, "{\"rating\":1,\"comment\":\"Spam\"}").andExpect(status().isCreated()),
				"$.data.id");
		deleteAs(user(Role.ADMIN), "/api/admin/platform-reviews/" + id).andExpect(status().isOk());
		asked(false);
		clock.forward(Duration.ofDays(14));
		asked(true);
	}

	@Test
	void sayingLaterKeepsTheAddresses() throws Exception {
		postAs(client, LATER, null).andExpect(status().isOk());
		Client saved = clients.findById(clientId).orElseThrow();
		assertThat(saved.getAddresses()).hasSize(2);
		assertThat(saved.getPlatformReviewLaterAt()).isEqualTo(clock.instant());
	}

	@Test
	void onlyClientsHaveAPrompt() throws Exception {
		getAs(null, PROMPT).andExpect(status().isUnauthorized());
		postAs(null, LATER, null).andExpect(status().isUnauthorized());
		for (Role role : new Role[] { Role.ARTISAN, Role.GUIDE, Role.SUPPORT, Role.ADMIN }) {
			User other = user(role);
			getAs(other, PROMPT).andExpect(status().isForbidden());
			postAs(other, LATER, null).andExpect(status().isForbidden());
		}
	}

	@Test
	void aClosedArtisanLeavesTheListOfWhoToReview() throws Exception {
		deliver(ship(potterOrder(paidOrders())));
		getAs(client, "/api/client/reviews/to-write").andExpect(status().isOk())
			.andExpect(jsonPath("$.data", hasSize(1)))
			.andExpect(jsonPath("$.data[0].target.id").value(potterId));
		userService.closeAndAnonymise(potter.getId());
		getAs(client, "/api/client/reviews/to-write").andExpect(status().isOk())
			.andExpect(jsonPath("$.data", hasSize(0)));
	}
}
