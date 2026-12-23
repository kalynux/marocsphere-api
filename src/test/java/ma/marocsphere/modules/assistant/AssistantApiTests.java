package ma.marocsphere.modules.assistant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.database.Collections;
import ma.marocsphere.modules.bookings.BookingApiTest;
import ma.marocsphere.modules.users.models.User;
import org.bson.Document;
import org.junit.jupiter.api.Test;

/** The client's AI assistant with the fake provider (3.9, D-62, D-63). */
class AssistantApiTests extends BookingApiTest {

	static String chat(String conversationId, String message) {
		return conversationId == null ? "{\"message\":\"%s\"}".formatted(message)
				: "{\"conversationId\":\"%s\",\"message\":\"%s\"}".formatted(conversationId, message);
	}

	@Test
	void aClientChatsAndEveryExchangeIsKept() throws Exception {
		// No conversation yet: the first message starts one and names it.
		var first = postAs(client, "/api/client/assistant/chat", chat(null, "What to see in Fes?"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.conversation.title").value("What to see in Fes?"))
			.andExpect(jsonPath("$.data.conversation.messageCount").value(2))
			.andExpect(jsonPath("$.data.message.role").value("USER"))
			.andExpect(jsonPath("$.data.message.body").value("What to see in Fes?"))
			.andExpect(jsonPath("$.data.reply.role").value("ASSISTANT"))
			.andExpect(jsonPath("$.data.reply.body").value(org.hamcrest.Matchers.containsString("0 earlier messages")))
			.andExpect(jsonPath("$.data.reply.sources[0]").value("fake"))
			.andExpect(jsonPath("$.data.reply.itinerary").doesNotExist());
		String id = read(first, "$.data.conversation.id");

		// The assistant gets the conversation so far, read from the database.
		postAs(client, "/api/client/assistant/chat", chat(id, "And in Meknes?"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.conversation.id").value(id))
			.andExpect(jsonPath("$.data.conversation.title").value("What to see in Fes?"))
			.andExpect(jsonPath("$.data.conversation.messageCount").value(4))
			.andExpect(jsonPath("$.data.reply.body").value(org.hamcrest.Matchers.containsString("2 earlier messages")));

		var history = getAs(client, "/api/client/assistant/conversations/" + id + "/messages")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.length()").value(4))
			.andExpect(jsonPath("$.data[0].body").value("What to see in Fes?"))
			.andExpect(jsonPath("$.data[1].role").value("ASSISTANT"))
			.andExpect(jsonPath("$.data[2].body").value("And in Meknes?"));
		String secondId = read(history, "$.data[1].id");
		getAs(client, "/api/client/assistant/conversations/" + id + "/messages?after=" + secondId + "&limit=1")
			.andExpect(jsonPath("$.data.length()").value(1))
			.andExpect(jsonPath("$.data[0].body").value("And in Meknes?"));
		getAs(client, "/api/client/assistant/conversations/" + id + "/messages?limit=2")
			.andExpect(jsonPath("$.data[0].body").value("And in Meknes?"));

		// An empty conversation, then a rename; the list shows the most recently active first.
		String empty = read(postAs(client, "/api/client/assistant/conversations", "{}")
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.title").doesNotExist())
			.andExpect(jsonPath("$.data.messageCount").value(0)), "$.data.id");
		patchAs(client, "/api/client/assistant/conversations/" + empty, "{\"title\":\"  Summer trip  \"}")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.title").value("Summer trip"));
		postAs(client, "/api/client/assistant/chat", chat(empty, "Hello"))
			.andExpect(jsonPath("$.data.conversation.title").value("Summer trip"));
		getAs(client, "/api/client/assistant/conversations")
			.andExpect(jsonPath("$.meta.total").value(2))
			.andExpect(jsonPath("$.data[0].id").value(empty))
			.andExpect(jsonPath("$.data[0].lastMessagePreview").value(org.hamcrest.Matchers.startsWith("Fake assistant")));

		deleteAs(client, "/api/client/assistant/conversations/" + id).andExpect(status().isOk());
		getAs(client, "/api/client/assistant/conversations/" + id).andExpect(status().isNotFound());
		assertThat(mongo.getCollection(Collections.ASSISTANT_MESSAGES).countDocuments(new Document("conversationId",
				new org.bson.types.ObjectId(id)))).isZero();
		assertThat(mongo.getCollection(Collections.ASSISTANT_MESSAGES).countDocuments()).isEqualTo(2);
	}

	@Test
	void aReplysTripDraftIsSavedAsAnAiItinerary() throws Exception {
		var exchange = postAs(client, "/api/client/assistant/chat", chat(null, "Plan me an itinerary please"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.reply.intent").value("itinerary"))
			.andExpect(jsonPath("$.data.reply.itinerary.title").value("Fake trip"))
			.andExpect(jsonPath("$.data.reply.itinerary.days.length()").value(2))
			.andExpect(jsonPath("$.data.reply.savedItineraryId").doesNotExist());
		String replyId = read(exchange, "$.data.reply.id");
		String questionId = read(exchange, "$.data.message.id");
		String conversation = read(exchange, "$.data.conversation.id");

		String itinerary = read(postAs(client, "/api/client/assistant/messages/" + replyId + "/itinerary", "")
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.title").value("Fake trip"))
			.andExpect(jsonPath("$.data.generatedByAi").value(true))
			.andExpect(jsonPath("$.data.days[1].city").value("Essaouira")), "$.data.id");
		getAs(client, "/api/client/itineraries/" + itinerary).andExpect(jsonPath("$.data.generatedByAi").value(true));
		getAs(client, "/api/client/assistant/conversations/" + conversation + "/messages")
			.andExpect(jsonPath("$.data[1].savedItineraryId").value(itinerary));

		postAs(client, "/api/client/assistant/messages/" + questionId + "/itinerary", "")
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("ASSISTANT_NO_ITINERARY"));
		postAs(client(), "/api/client/assistant/messages/" + replyId + "/itinerary", "")
			.andExpect(status().isNotFound());
	}

	@Test
	void messagesAreCheckedAndConversationsStayTheirClients() throws Exception {
		postAs(client, "/api/client/assistant/chat", "{\"message\":\"  \"}")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.message").exists());
		postAs(client, "/api/client/assistant/chat", chat(null, "x".repeat(4001)))
			.andExpect(status().isBadRequest());
		postAs(client, "/api/client/assistant/chat", chat("nope", "Hi")).andExpect(status().isNotFound());
		patchAs(client, "/api/client/assistant/conversations/" + "0".repeat(24), "{\"title\":\"x\"}")
			.andExpect(status().isNotFound());

		String id = read(postAs(client, "/api/client/assistant/chat", chat(null, "Hi")), "$.data.conversation.id");
		User other = client();
		getAs(other, "/api/client/assistant/conversations/" + id).andExpect(status().isNotFound());
		getAs(other, "/api/client/assistant/conversations/" + id + "/messages").andExpect(status().isNotFound());
		postAs(other, "/api/client/assistant/chat", chat(id, "Hi")).andExpect(status().isNotFound());
		patchAs(other, "/api/client/assistant/conversations/" + id, "{\"title\":\"Mine\"}").andExpect(status().isNotFound());
		deleteAs(other, "/api/client/assistant/conversations/" + id).andExpect(status().isNotFound());
		getAs(other, "/api/client/assistant/conversations").andExpect(jsonPath("$.meta.total").value(0));
		getAs(guide, "/api/client/assistant/conversations").andExpect(status().isForbidden());
		getAs(null, "/api/client/assistant/conversations").andExpect(status().isUnauthorized());
		postAs(null, "/api/client/assistant/chat", chat(null, "Hi")).andExpect(status().isUnauthorized());
	}

	@Test
	void closingTheAccountDeletesItsConversations() throws Exception {
		postAs(client, "/api/client/assistant/chat", chat(null, "Hi"));
		postAs(client, "/api/client/assistant/chat", chat(null, "Hello again"));
		User other = client();
		postAs(other, "/api/client/assistant/chat", chat(null, "Mine"));
		User admin = user(Role.ADMIN);
		String profile = clients.findByUserId(client.getId()).orElseThrow().getId();
		deleteAs(admin, "/api/admin/clients/" + profile).andExpect(status().isOk());
		assertThat(mongo.getCollection(Collections.ASSISTANT_CONVERSATIONS).countDocuments()).isEqualTo(1);
		assertThat(mongo.getCollection(Collections.ASSISTANT_MESSAGES).countDocuments()).isEqualTo(2);
	}

	@Test
	void migrationCreatesTheIndexes() {
		List<String> conversations = mongo.getCollection(Collections.ASSISTANT_CONVERSATIONS).listIndexes()
			.map(d -> d.getString("name")).into(new java.util.ArrayList<>());
		List<String> messages = mongo.getCollection(Collections.ASSISTANT_MESSAGES).listIndexes()
			.map(d -> d.getString("name")).into(new java.util.ArrayList<>());
		assertThat(conversations).contains("client_recent");
		assertThat(messages).contains("conversation_time", "client");
	}
}
