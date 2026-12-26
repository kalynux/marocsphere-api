package ma.marocsphere.modules.notifications;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.database.Transactions;
import ma.marocsphere.modules.bookings.BookingApiTest;
import ma.marocsphere.modules.mail.models.MailTemplate;
import ma.marocsphere.modules.mail.models.OutboxMail;
import ma.marocsphere.modules.messaging.events.MessagingEvents;
import ma.marocsphere.modules.messaging.models.Conversation;
import ma.marocsphere.modules.messaging.models.Message;
import ma.marocsphere.modules.support.models.SupportAgent;
import ma.marocsphere.modules.support.repositories.SupportAgentRepository;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.models.UserStatus;
import ma.marocsphere.support.Mailbox;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.mongodb.core.query.Query;

/** The mails about messages (launch plan P1.2, D-78): one per burst, only for what stays unread. */
class MessageMailTests extends BookingApiTest {

	static final String CLIENT = "/api/client/conversations";

	static final String GUIDE = "/api/guide/conversations";

	static final String MINE = "/api/account/support/conversations";

	static final String INBOX = "/api/support/conversations";

	@Autowired
	SupportAgentRepository agents;

	@Autowired
	ApplicationEventPublisher events;

	@Autowired
	Transactions transactions;

	OutboxMail only(User who) {
		List<OutboxMail> mails = Mailbox.of(mongo, who);
		assertThat(mails).hasSize(1);
		return mails.getFirst();
	}

	String withGuide() throws Exception {
		return read(postAs(client, CLIENT, "{\"providerType\":\"GUIDE\",\"providerId\":\"%s\"}".formatted(guideId))
			.andExpect(status().is2xxSuccessful()), "$.data.id");
	}

	void write(User as, String base, String id, String body) throws Exception {
		postAs(as, base + "/" + id + "/messages", "{\"body\":\"" + body + "\"}").andExpect(status().isCreated());
	}

	@Test
	void aBurstIsOneMailTenMinutesLaterWithoutItsWords() throws Exception {
		String id = withGuide();
		write(client, CLIENT, id, "Are you free on Monday?");
		write(client, CLIENT, id, "Or on Tuesday?");
		OutboxMail mail = only(guide);
		assertThat(mail.getTemplate()).isEqualTo(MailTemplate.MESSAGE_RECEIVED);
		assertThat(mail.getNextAttemptAt()).isEqualTo(mail.getCreatedAt().plus(Duration.ofMinutes(10)));
		assertThat(mail.getText()).contains("Test CLIENT wrote to you")
			.contains("https://partner.example.test/messages?conversation=" + id)
			.contains("https://www.example.test/stop-emails?kind=MESSAGES&token=")
			.doesNotContain("Monday");
	}

	@Test
	void readingOrAnsweringWithdrawsItAndTheNextMessageHasItsOwn() throws Exception {
		String id = withGuide();
		write(client, CLIENT, id, "Hello");
		getAs(guide, GUIDE + "/" + id + "/messages").andExpect(status().isOk());
		assertThat(Mailbox.of(mongo, guide)).isEmpty();

		write(client, CLIENT, id, "Still there?");
		assertThat(Mailbox.of(mongo, guide)).hasSize(1);
		write(guide, GUIDE, id, "Yes");
		assertThat(Mailbox.of(mongo, guide)).isEmpty();
		assertThat(only(client).getText()).contains("https://www.example.test/account/messages?conversation=" + id);
	}

	@Test
	void anAgentAndTheRequesterGetTheirs() throws Exception {
		User agent = user(Role.SUPPORT);
		agents.save(new SupportAgent(agent.getId(), null, null));
		String id = read(postAs(client, MINE, null).andExpect(status().isCreated()), "$.data.id");
		write(client, MINE, id, "Help");
		assertThat(Mailbox.of(mongo, agent)).as("the queue is watched, nobody is told").isEmpty();
		write(agent, INBOX, id, "Let me check");
		assertThat(only(client).getText()).contains("MarocSphere support wrote to you",
				"https://www.example.test/account/support");
		write(client, MINE, id, "Thanks");
		assertThat(only(agent).getText()).contains("https://admin.example.test/inbox?conversation=" + id);

		Mailbox.empty(mongo);
		postAs(agent, INBOX + "/" + id + "/close", null).andExpect(status().isOk());
		assertThat(only(client).getTemplate()).isEqualTo(MailTemplate.SUPPORT_CLOSED);
		postAs(agent, INBOX + "/" + id + "/close", null).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("SUPPORT_CONVERSATION_CLOSED"));
		assertThat(Mailbox.of(mongo, client)).hasSize(1);
	}

	@Test
	void aSuspendedAccountGetsNone() throws Exception {
		String id = withGuide();
		guide.setStatus(UserStatus.SUSPENDED);
		users.save(guide);
		write(client, CLIENT, id, "Hello");
		assertThat(Mailbox.of(mongo, guide)).isEmpty();
	}

	@Test
	void anAccountSuspendedWhileItsMailWaitsDoesNotGetIt() throws Exception {
		String id = withGuide();
		write(client, CLIENT, id, "Hello");
		assertThat(Mailbox.of(mongo, guide)).hasSize(1);
		postAs(user(Role.ADMIN), "/api/admin/guides/" + guideId + "/suspend", "{\"reason\":\"Complaints\"}")
			.andExpect(status().isOk());
		assertThat(Mailbox.of(mongo, guide)).isEmpty();
	}

	@Test
	void aClosedRequestToldTwiceIsOneMail() throws Exception {
		User agent = user(Role.SUPPORT);
		agents.save(new SupportAgent(agent.getId(), null, null));
		String id = read(postAs(client, MINE, null).andExpect(status().isCreated()), "$.data.id");
		write(client, MINE, id, "Help");
		postAs(agent, INBOX + "/" + id + "/close", null).andExpect(status().isOk());
		tellAgain(new MessagingEvents.SupportClosed(mongo.findById(id, Conversation.class)));
		assertThat(Mailbox.kinds(mongo, client)).containsExactly(MailTemplate.SUPPORT_CLOSED);
	}

	void tellAgain(Object event) {
		transactions.write(() -> {
			events.publishEvent(event);
			return null;
		});
	}

	/** Each message is saved in a transaction that writes the same conversation: none may be lost. */
	@Test
	void messagesSentAtTheSameMomentAreAllKept() throws Exception {
		String id = withGuide();
		int count = 8;
		try (ExecutorService pool = Executors.newFixedThreadPool(4)) {
			List<Future<Integer>> sent = new ArrayList<>();
			for (int i = 0; i < count; i++) {
				String body = "{\"body\":\"Message " + i + "\"}";
				sent.add(pool.submit(() -> postAs(client, CLIENT + "/" + id + "/messages", body).andReturn()
					.getResponse()
					.getStatus()));
			}
			for (Future<Integer> f : sent) {
				assertThat(f.get()).isEqualTo(201);
			}
		}
		assertThat(mongo.count(new Query(), Message.class)).isEqualTo(count);
		getAs(guide, GUIDE + "/" + id).andExpect(jsonPath("$.data.unread").value(count));
		assertThat(Mailbox.of(mongo, guide)).hasSize(1);
	}
}
