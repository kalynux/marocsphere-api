package ma.marocsphere.modules.reports;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.database.Collections;
import ma.marocsphere.modules.bookings.BookingApiTest;
import ma.marocsphere.modules.bookings.models.ProviderType;
import ma.marocsphere.modules.reviews.models.Review;
import ma.marocsphere.modules.users.models.User;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.test.web.servlet.ResultActions;

/** What the report tests share: a support agent, an admin, and short ways to report and decide. */
abstract class ReportApiTest extends BookingApiTest {

	static final String CASES = "/api/admin/report-cases";

	User support;

	User admin;

	@BeforeEach
	void aTeam() {
		support = user(Role.SUPPORT);
		admin = user(Role.ADMIN);
	}

	String artisanId() {
		return artisans.findByUserId(artisan.getId()).orElseThrow().getId();
	}

	String clientId(User c) {
		return clients.findByUserId(c.getId()).orElseThrow().getId();
	}

	ResultActions report(User as, String type, String id, String reason, String note) throws Exception {
		return postAs(as, "/api/account/reports", """
				{"itemType":"%s","itemId":"%s","reason":"%s","note":%s}"""
			.formatted(type, id, reason, note == null ? "null" : "\"" + note + "\""));
	}

	void reported(User as, String type, String id) throws Exception {
		report(as, type, id, "OFFENSIVE", "Please look").andExpect(status().isCreated());
	}

	/** Written straight to the database: who may review is tested with the reviews. */
	String reviewOfTheArtisan(User author, String comment) {
		Review r = new Review(clientId(author), author.getId(), ProviderType.ARTISAN, artisanId(), artisan.getId());
		r.setRating(1);
		r.setComment(comment);
		return mongo.save(r).getId();
	}

	String conversationWithTheGuide(User c) throws Exception {
		return read(postAs(c, "/api/client/conversations", "{\"providerType\":\"GUIDE\",\"providerId\":\"%s\"}"
			.formatted(guideId)), "$.data.id");
	}

	/** {@code side}: client or guide. */
	String write(User as, String side, String conversation, String body) throws Exception {
		return read(postAs(as, "/api/" + side + "/conversations/" + conversation + "/messages",
				"{\"body\":\"" + body + "\"}").andExpect(status().isCreated()), "$.data.id");
	}

	/** The only case of the queue. */
	String theCase() throws Exception {
		List<String> ids = read(getAs(admin, CASES).andExpect(status().isOk()), "$.data[*].id");
		if (ids.size() != 1) {
			throw new AssertionError("expected one open case, found " + ids);
		}
		return ids.getFirst();
	}

	ResultActions decide(User as, String id, String action, String reason) throws Exception {
		return postAs(as, CASES + "/" + id + "/" + action,
				reason == null ? "{}" : "{\"reason\":\"%s\"}".formatted(reason));
	}

	/** The outcomes this person was told. */
	List<String> outcomes(User as) throws Exception {
		return read(getAs(as, "/api/account/notifications").andExpect(status().isOk()),
				"$.data[?(@.kind == 'REPORT_DECIDED')].data.outcome");
	}

	List<Document> cases() {
		return mongo.getCollection(Collections.REPORT_CASES).find().into(new ArrayList<>());
	}
}
