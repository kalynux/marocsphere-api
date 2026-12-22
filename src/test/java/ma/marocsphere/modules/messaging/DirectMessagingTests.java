package ma.marocsphere.modules.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;

import ma.marocsphere.modules.bookings.BookingApiTest;
import ma.marocsphere.modules.guides.models.Guide;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.services.UserService;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.test.web.servlet.ResultActions;

/** Conversations between clients and artisans or guides (3.7, D-58). */
class DirectMessagingTests extends BookingApiTest {

	@Autowired
	UserService userService;

	String clientId(User c) {
		return clients.findByUserId(c.getId()).orElseThrow().getId();
	}

	String artisanId() {
		return artisans.findByUserId(artisan.getId()).orElseThrow().getId();
	}

	ResultActions openWithGuide(User as) throws Exception {
		return postAs(as, "/api/client/conversations", "{\"providerType\":\"GUIDE\",\"providerId\":\"%s\"}"
			.formatted(guideId));
	}

	String send(User as, String base, String id, String body) throws Exception {
		return read(postAs(as, base + "/" + id + "/messages", "{\"body\":\"" + body + "\"}")
			.andExpect(status().isCreated()), "$.data.id");
	}

	List<String> kinds(User as) throws Exception {
		return read(getAs(as, "/api/account/notifications"), "$.data[*].kind");
	}

	@Test
	void aClientWritesToAnyListedProviderAndTheConversationIsFoundAgain() throws Exception {
		String id = read(openWithGuide(client).andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.type").value("DIRECT"))
			.andExpect(jsonPath("$.data.with.type").value("GUIDE"))
			.andExpect(jsonPath("$.data.with.id").value(guideId))
			.andExpect(jsonPath("$.data.with.name").value("Test GUIDE"))
			.andExpect(jsonPath("$.data.unread").value(0)), "$.data.id");
		openWithGuide(client).andExpect(status().isOk()).andExpect(jsonPath("$.data.id").value(id));

		postAs(client, "/api/client/conversations", "{\"providerType\":\"ARTISAN\",\"providerId\":\"%s\"}"
			.formatted(artisanId())).andExpect(status().isCreated());
		getAs(client, "/api/client/conversations").andExpect(jsonPath("$.data", hasSize(2)));
		postAs(client, "/api/client/conversations", "{\"providerType\":\"GUIDE\",\"providerId\":\"%s\"}"
			.formatted(new ObjectId())).andExpect(status().isNotFound());
		postAs(client, "/api/client/conversations", "{\"providerType\":\"GUIDE\",\"providerId\":\"nope\"}")
			.andExpect(status().isBadRequest());

		// A guide who is no longer listed cannot be written to first…
		User other = client();
		mongo.updateFirst(Query.query(Criteria.where("_id").is(guideId)), Update.update("available", false), Guide.class);
		openWithGuide(other).andExpect(status().isNotFound());
		// …but an existing conversation stays.
		openWithGuide(client).andExpect(status().isOk());
	}

	@Test
	void aProviderWritesFirstOnlyToAClientWhoBookedThem() throws Exception {
		postAs(guide, "/api/guide/conversations", "{\"clientId\":\"%s\"}".formatted(clientId(client)))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("MESSAGING_NOT_ALLOWED"));

		// The guide finds the client's id on the booking.
		String booking = bookAndPay(client, "EXPERIENCE", experienceId, at("09:00"), 1, null);
		String bookedBy = read(getAs(guide, "/api/guide/reservations/" + booking).andExpect(status().isOk()),
				"$.data.client.id");
		assertThat(bookedBy).isEqualTo(clientId(client));
		String id = read(postAs(guide, "/api/guide/conversations", "{\"clientId\":\"%s\"}".formatted(bookedBy))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.with.type").value("CLIENT"))
			.andExpect(jsonPath("$.data.with.id").value(clientId(client))), "$.data.id");
		openWithGuide(client).andExpect(status().isOk()).andExpect(jsonPath("$.data.id").value(id));

		// The artisan was not booked.
		postAs(artisan, "/api/artisan/conversations", "{\"clientId\":\"%s\"}".formatted(clientId(client)))
			.andExpect(status().isConflict());
		postAs(artisan, "/api/artisan/conversations", "{\"clientId\":\"%s\"}".formatted(new ObjectId()))
			.andExpect(status().isNotFound());
	}

	@Test
	void messagesMoveTheUnreadCountersAndABurstNotifiesOnce() throws Exception {
		String id = read(openWithGuide(client).andExpect(status().isCreated()), "$.data.id");
		send(client, "/api/client/conversations", id, "Hello");
		send(client, "/api/client/conversations", id, "Are you free on Saturday?");

		getAs(guide, "/api/guide/conversations").andExpect(jsonPath("$.data", hasSize(1)))
			.andExpect(jsonPath("$.data[0].unread").value(2))
			.andExpect(jsonPath("$.data[0].lastMessagePreview").value("Are you free on Saturday?"))
			.andExpect(jsonPath("$.data[0].lastMessageMine").value(false))
			.andExpect(jsonPath("$.data[0].with.name").value("Test CLIENT"));
		assertThat(kinds(guide)).containsExactly("MESSAGE_RECEIVED");
		getAs(guide, "/api/account/notifications").andExpect(jsonPath("$.data[0].message").value("Test CLIENT : Hello"))
			.andExpect(jsonPath("$.data[0].data.conversationId").value(id))
			.andExpect(jsonPath("$.data[0].refType").value("CONVERSATION"));

		getAs(guide, "/api/guide/conversations/" + id + "/messages").andExpect(status().isOk())
			.andExpect(jsonPath("$.data", hasSize(2)))
			.andExpect(jsonPath("$.data[0].body").value("Hello"))
			.andExpect(jsonPath("$.data[0].mine").value(false))
			.andExpect(jsonPath("$.data[0].senderRole").value("CLIENT"))
			.andExpect(jsonPath("$.data[0].senderName").value("Test CLIENT"));
		getAs(guide, "/api/guide/conversations/" + id).andExpect(jsonPath("$.data.unread").value(0));

		send(guide, "/api/guide/conversations", id, "Yes, I am");
		getAs(client, "/api/client/conversations/" + id).andExpect(jsonPath("$.data.unread").value(1))
			.andExpect(jsonPath("$.data.lastMessageMine").value(false));
		assertThat(kinds(client)).containsExactly("MESSAGE_RECEIVED");

		// The guide read everything, so the client's next message notifies again.
		send(client, "/api/client/conversations", id, "Great");
		assertThat(kinds(guide)).containsExactly("MESSAGE_RECEIVED", "MESSAGE_RECEIVED");
	}

	@Test
	void pagesOfMessagesGoForwardForPollingAndBackForHistory() throws Exception {
		String id = read(openWithGuide(client).andExpect(status().isCreated()), "$.data.id");
		List<String> ids = new ArrayList<>();
		for (int i = 1; i <= 5; i++) {
			ids.add(send(client, "/api/client/conversations", id, "m" + i));
		}
		String base = "/api/client/conversations/" + id + "/messages";
		assertThat(this.<List<String>>read(getAs(client, base + "?limit=2"), "$.data[*].body")).containsExactly("m4", "m5");
		assertThat(this.<List<String>>read(getAs(client, base + "?limit=2&before=" + ids.get(3)), "$.data[*].body"))
			.containsExactly("m2", "m3");
		assertThat(this.<List<String>>read(getAs(client, base + "?after=" + ids.get(2)), "$.data[*].body"))
			.containsExactly("m4", "m5");
		assertThat(this.<List<String>>read(getAs(client, base + "?after=" + ids.get(4)), "$.data[*].body")).isEmpty();
		getAs(client, base + "?limit=0").andExpect(status().isBadRequest());
		getAs(client, base + "?after=" + new ObjectId()).andExpect(status().isBadRequest());
		getAs(client, base + "?after=" + ids.get(0) + "&before=" + ids.get(1)).andExpect(status().isBadRequest());
	}

	@Test
	void onlyTheTwoSidesReadAndWrite() throws Exception {
		String id = read(openWithGuide(client).andExpect(status().isCreated()), "$.data.id");
		getAs(client(), "/api/client/conversations/" + id + "/messages").andExpect(status().isNotFound());
		getAs(artisan, "/api/artisan/conversations/" + id).andExpect(status().isNotFound());
		getAs(guide, "/api/artisan/conversations/" + id).andExpect(status().isForbidden());
		postAs(client, "/api/client/conversations/" + id + "/messages", "{\"body\":\"  \"}")
			.andExpect(status().isBadRequest());
		postAs(client, "/api/client/conversations/" + id + "/messages", "{\"body\":\"" + "x".repeat(4001) + "\"}")
			.andExpect(status().isBadRequest());

		userService.closeAndAnonymise(guide.getId());
		postAs(client, "/api/client/conversations/" + id + "/messages", "{\"body\":\"Hello?\"}")
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("ACCOUNT_CLOSED"));
		getAs(client, "/api/client/conversations/" + id).andExpect(jsonPath("$.data.with.name").doesNotExist());
	}
}
