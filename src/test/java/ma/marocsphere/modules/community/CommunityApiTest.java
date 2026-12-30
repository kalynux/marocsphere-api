package ma.marocsphere.modules.community;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.modules.bookings.BookingApiTest;
import ma.marocsphere.modules.community.models.Post;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.support.Pictures;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;

/** What the community tests share: two travellers, a support agent, an admin, and short ways to post. */
abstract class CommunityApiTest extends BookingApiTest {

	static final String PUBLIC = "/api/public/community";

	static final String MINE = "/api/client/community";

	static final String STAFF = "/api/admin/community";

	User amina;

	User support;

	User admin;

	@BeforeEach
	void travellersAndStaff() {
		amina = named(client(), "Amina", "Bennani");
		named(client, "John", "Smith");
		support = user(Role.SUPPORT);
		admin = user(Role.ADMIN);
	}

	User named(User u, String first, String last) {
		u.setFirstName(first);
		u.setLastName(last);
		return users.save(u);
	}

	/** A body with this text, and maybe a group and tags written as {@code TYPE:id}. */
	static String body(String text, String groupId, String... tags) {
		List<String> list = java.util.Arrays.stream(tags)
			.map(t -> "{\"type\":\"%s\",\"id\":\"%s\"}".formatted(t.split(":")[0], t.split(":")[1]))
			.toList();
		return "{\"text\":%s,\"groupId\":%s,\"tags\":[%s]}".formatted(text == null ? "null" : "\"" + text + "\"",
				groupId == null ? "null" : "\"" + groupId + "\"", String.join(",", list));
	}

	ResultActions create(User as, String body) throws Exception {
		return postAs(as, MINE + "/posts", body);
	}

	String draft(User as, String body) throws Exception {
		return read(create(as, body).andExpect(status().isCreated()), "$.data.id");
	}

	ResultActions publish(User as, String id) throws Exception {
		return postAs(as, MINE + "/posts/" + id + "/publish", null);
	}

	String posted(User as, String text) throws Exception {
		return postedAs(as, body(text, null));
	}

	String postedAs(User as, String body) throws Exception {
		String id = draft(as, body);
		publish(as, id).andExpect(status().isOk());
		return id;
	}

	ResultActions photo(User as, String post) throws Exception {
		return call(multipart(MINE + "/posts/" + post + "/images")
			.file(new MockMultipartFile("file", "a.png", "image/png", Pictures.png(60, 40))), as);
	}

	ResultActions report(User as, String post) throws Exception {
		return postAs(as, "/api/account/reports",
				"{\"itemType\":\"POST\",\"itemId\":\"%s\",\"reason\":\"OFFENSIVE\"}".formatted(post));
	}

	/** The ids of a list, in its order. */
	List<String> ids(User as, String path) throws Exception {
		return read(getAs(as, path).andExpect(status().isOk()), "$.data[*].id");
	}

	String groupId(String slug) throws Exception {
		return read(getAs(null, PUBLIC + "/groups/" + slug).andExpect(status().isOk()), "$.data.id");
	}

	Post post(String id) {
		return mongo.findById(id, Post.class);
	}

	List<String> notified(User as, String kind) throws Exception {
		return read(getAs(as, "/api/account/notifications").andExpect(status().isOk()),
				"$.data[?(@.kind == '" + kind + "')].id");
	}
}
