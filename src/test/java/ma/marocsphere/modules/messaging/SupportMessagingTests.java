package ma.marocsphere.modules.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.modules.support.models.SupportAgent;
import ma.marocsphere.modules.support.repositories.SupportAgentRepository;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.services.UserService;
import ma.marocsphere.support.ApiTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Support conversations: one open per user, a shared queue, the first answer takes it (3.7, D-58). */
class SupportMessagingTests extends ApiTest {

	static final String MINE = "/api/account/support/conversations";

	static final String INBOX = "/api/support/conversations";

	@Autowired
	SupportAgentRepository agents;

	@Autowired
	UserService userService;

	User agentA;

	User agentB;

	@BeforeEach
	void twoAgents() {
		agentA = agent();
		agentB = agent();
	}

	User agent() {
		User u = user(Role.SUPPORT);
		agents.save(new SupportAgent(u.getId(), null, null));
		return u;
	}

	String open(User as) throws Exception {
		return read(postAs(as, MINE, null).andExpect(status().isCreated()), "$.data.id");
	}

	void write(User as, String path, String body) throws Exception {
		postAs(as, path, "{\"body\":\"" + body + "\"}").andExpect(status().isCreated());
	}

	List<String> kinds(User as) throws Exception {
		return read(getAs(as, "/api/account/notifications"), "$.data[*].kind");
	}

	@Test
	void theFirstAgentToAnswerTakesTheConversation() throws Exception {
		User client = user(Role.CLIENT);
		String id = open(client);
		postAs(client, MINE, null).andExpect(status().isOk()).andExpect(jsonPath("$.data.id").value(id));
		// Opening the chat alone asks nothing: the queue waits for a message.
		getAs(agentA, INBOX + "?view=QUEUE").andExpect(jsonPath("$.data", hasSize(0)));
		write(client, MINE + "/" + id + "/messages", "My booking is missing");
		assertThat(kinds(agentA)).as("the queue is watched, nobody is notified").isEmpty();

		getAs(agentA, INBOX + "?view=QUEUE").andExpect(jsonPath("$.data", hasSize(1)))
			.andExpect(jsonPath("$.data[0].requester.role").value("CLIENT"))
			.andExpect(jsonPath("$.data[0].requester.email").value(client.getEmail()))
			.andExpect(jsonPath("$.data[0].agent").doesNotExist())
			.andExpect(jsonPath("$.data[0].unread").value(1));
		getAs(agentB, INBOX + "/" + id + "/messages").andExpect(status().isOk()).andExpect(jsonPath("$.data", hasSize(1)));

		write(agentA, INBOX + "/" + id + "/messages", "Let me check");
		getAs(agentB, INBOX + "?view=QUEUE").andExpect(jsonPath("$.data", hasSize(0)));
		getAs(agentA, INBOX).andExpect(jsonPath("$.data", hasSize(1)))
			.andExpect(jsonPath("$.data[0].agent.userId").value(agentA.getId()))
			.andExpect(jsonPath("$.data[0].lastMessageFromSupport").value(true));
		postAs(agentB, INBOX + "/" + id + "/messages", "{\"body\":\"Me too\"}").andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("SUPPORT_CONVERSATION_TAKEN"));
		postAs(agentB, INBOX + "/" + id + "/close", null).andExpect(status().isConflict());

		getAs(client, MINE + "/" + id).andExpect(jsonPath("$.data.with.type").value("SUPPORT"))
			.andExpect(jsonPath("$.data.with.name").value("Test SUPPORT"))
			.andExpect(jsonPath("$.data.unread").value(1));
		getAs(client, "/api/account/notifications").andExpect(jsonPath("$.data[0].kind").value("MESSAGE_RECEIVED"))
			.andExpect(jsonPath("$.data[0].message").value("Le support MarocSphere : Let me check"));
		getAs(client, MINE + "/" + id + "/messages").andExpect(jsonPath("$.data[1].senderRole").value("SUPPORT"))
			.andExpect(jsonPath("$.data[1].mine").value(false));

		write(client, MINE + "/" + id + "/messages", "Thanks");
		assertThat(kinds(agentA)).containsExactly("MESSAGE_RECEIVED");
	}

	@Test
	void closingEndsItAndTheUserOpensANewOne() throws Exception {
		User artisan = user(Role.ARTISAN);
		String id = open(artisan);
		write(artisan, MINE + "/" + id + "/messages", "Help");
		write(agentA, INBOX + "/" + id + "/messages", "Done");

		postAs(agentA, INBOX + "/" + id + "/close", null).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.open").value(false));
		postAs(agentA, INBOX + "/" + id + "/close", null).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("SUPPORT_CONVERSATION_CLOSED"));
		assertThat(kinds(artisan)).first().isEqualTo("SUPPORT_CONVERSATION_CLOSED");
		postAs(artisan, MINE + "/" + id + "/messages", "{\"body\":\"Again\"}").andExpect(status().isConflict());
		getAs(agentA, INBOX + "?view=CLOSED").andExpect(jsonPath("$.data", hasSize(1)));

		String second = open(artisan);
		assertThat(second).isNotEqualTo(id);
		// Nobody took it: any agent may close it.
		postAs(agentB, INBOX + "/" + second + "/close", null).andExpect(status().isOk());
		getAs(agentB, INBOX + "?view=CLOSED").andExpect(jsonPath("$.data", hasSize(1)));
	}

	@Test
	void aSuspendedAgentsConversationsGoBackToTheQueueAndAClosedUsersAreClosed() throws Exception {
		User client = user(Role.CLIENT);
		String id = open(client);
		write(agentA, INBOX + "/" + id + "/messages", "Hello");
		userService.suspend(agentA.getId(), "Left");
		getAs(agentB, INBOX + "?view=QUEUE").andExpect(jsonPath("$.data", hasSize(1)));
		write(agentB, INBOX + "/" + id + "/messages", "I take over");

		userService.closeAndAnonymise(client.getId());
		getAs(agentB, INBOX + "?view=MINE").andExpect(jsonPath("$.data", hasSize(0)));
		getAs(agentB, INBOX + "?view=CLOSED").andExpect(jsonPath("$.data", hasSize(1)));
	}

	@Test
	void onlyClientsArtisansAndGuidesAskAndOnlyAgentsAnswer() throws Exception {
		postAs(user(Role.ADMIN), MINE, null).andExpect(status().isForbidden());
		postAs(agentA, MINE, null).andExpect(status().isForbidden());
		String id = open(user(Role.GUIDE));
		getAs(user(Role.CLIENT), MINE + "/" + id).andExpect(status().isNotFound());
		getAs(user(Role.ADMIN), INBOX).andExpect(status().isForbidden());
		getAs(agentA, INBOX + "?view=OTHER").andExpect(status().isBadRequest());
	}
}
