package ma.marocsphere.modules.community;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.database.Collections;
import ma.marocsphere.modules.users.models.User;
import org.junit.jupiter.api.Test;

/** What staff, the reports, a block and the end of an account do to the posts (launch plan P6.1, D-103). */
class CommunityModerationTests extends CommunityApiTest {

	static final String CASES = "/api/admin/report-cases";

	String caseOf(String post) throws Exception {
		List<String> ids = read(getAs(support, CASES).andExpect(status().isOk()),
				"$.data[?(@.itemId == '" + post + "')].id");
		assertThat(ids).hasSize(1);
		return ids.getFirst();
	}

	boolean onSite(String id) throws Exception {
		return getAs(null, PUBLIC + "/posts/" + id).andReturn().getResponse().getStatus() == 200;
	}

	String reportedByThree() throws Exception {
		String id = posted(amina, "Something people report");
		report(client, id).andExpect(status().isCreated());
		report(client(), id).andExpect(status().isCreated());
		assertThat(onSite(id)).as("two reports leave it").isTrue();
		report(guide, id).andExpect(status().isCreated());
		return id;
	}

	// ── Staff ────────────────────────────────────────────────────────────────

	@Test
	void staffHideAPostWithAReasonAndShowItAgain() throws Exception {
		String id = posted(amina, "Buy my watches");
		postAs(support, STAFF + "/posts/" + id + "/hide", "{\"reason\":\" \"}").andExpect(status().isBadRequest());
		postAs(support, STAFF + "/posts/" + id + "/hide", "{\"reason\":\"Advertising\"}").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.onSite").value(false))
			.andExpect(jsonPath("$.data.hiddenBy").value(support.getId()))
			.andExpect(jsonPath("$.data.author.email").value(amina.getEmail()));
		assertThat(onSite(id)).isFalse();
		putAs(client, MINE + "/posts/" + id + "/like", null).andExpect(status().isNotFound());
		getAs(amina, MINE + "/posts/mine/" + id).andExpect(jsonPath("$.data.hidden.reason").value("Advertising"))
			.andExpect(jsonPath("$.data.hidden.automatic").value(false));
		assertThat(notified(amina, "CLIENT_POST_HIDDEN")).hasSize(1);
		postAs(support, STAFF + "/posts/" + id + "/hide", "{\"reason\":\"Advertising\"}").andExpect(status().isOk());
		assertThat(notified(amina, "CLIENT_POST_HIDDEN")).as("the same decision twice").hasSize(1);
		assertThat(ids(support, STAFF + "/posts?hidden=true")).containsExactly(id);
		assertThat(ids(support, STAFF + "/posts?hidden=false")).isEmpty();
		assertThat(ids(support, STAFF + "/posts?q=WATCHES")).containsExactly(id);
		assertThat(ids(support, STAFF + "/posts?authorUserId=" + client.getId())).isEmpty();

		postAs(support, STAFF + "/posts/" + id + "/unhide", null).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.onSite").value(true));
		assertThat(onSite(id)).isTrue();
		assertThat(notified(amina, "CLIENT_POST_SHOWN")).hasSize(1);
	}

	@Test
	void eachStaffRouteNeedsItsPermission() throws Exception {
		String id = posted(amina, "Hello");
		User data = user(Role.ADMIN_DATA);
		getAs(null, STAFF + "/posts").andExpect(status().isUnauthorized());
		getAs(client, STAFF + "/posts").andExpect(status().isForbidden());
		getAs(data, STAFF + "/posts/" + id).andExpect(status().isOk());
		postAs(data, STAFF + "/posts/" + id + "/hide", "{\"reason\":\"x\"}").andExpect(status().isForbidden());
		postAs(support, STAFF + "/groups", group("surf")).andExpect(status().isForbidden());
		getAs(support, STAFF + "/posts/" + draft(amina, body("Draft", null))).andExpect(status().isNotFound());
	}

	// ── Reports ──────────────────────────────────────────────────────────────

	@Test
	void threeReportsHideAPostUntilStaffLookAtIt() throws Exception {
		String id = reportedByThree();
		assertThat(onSite(id)).isFalse();
		getAs(amina, MINE + "/posts/mine/" + id).andExpect(jsonPath("$.data.hidden.automatic").value(true))
			.andExpect(jsonPath("$.data.hidden.reason").doesNotExist());
		assertThat(notified(amina, "CLIENT_POST_HIDDEN")).hasSize(1);

		String reported = caseOf(id);
		getAs(support, CASES + "/" + reported).andExpect(jsonPath("$.data.itemType").value("POST"))
			.andExpect(jsonPath("$.data.itemState").value("HIDDEN"))
			.andExpect(jsonPath("$.data.copies[0].text").value("Something people report"));
		postAs(support, CASES + "/" + reported + "/dismiss", "{}").andExpect(status().isOk());
		assertThat(onSite(id)).as("staff found no problem").isTrue();
		assertThat(notified(amina, "CLIENT_POST_SHOWN")).hasSize(1);

		for (User who : List.of(client, client(), guide, artisan)) {
			report(who, id).andExpect(status().isCreated());
		}
		assertThat(onSite(id)).as("staff looked at it already").isTrue();
	}

	@Test
	void staffKeepItHiddenWithTheirOwnReason() throws Exception {
		String id = reportedByThree();
		postAs(support, CASES + "/" + caseOf(id) + "/hide", "{\"reason\":\"Insults\"}").andExpect(status().isOk());
		getAs(amina, MINE + "/posts/mine/" + id).andExpect(jsonPath("$.data.hidden.automatic").value(false))
			.andExpect(jsonPath("$.data.hidden.reason").value("Insults"));
		assertThat(onSite(id)).isFalse();
	}

	@Test
	void aDismissalNeverShowsWhatStaffHadHidden() throws Exception {
		String id = posted(amina, "Hello");
		report(client, id).andExpect(status().isCreated());
		postAs(support, STAFF + "/posts/" + id + "/hide", "{\"reason\":\"x\"}").andExpect(status().isOk());
		postAs(support, CASES + "/" + caseOf(id) + "/dismiss", "{}").andExpect(status().isOk());
		assertThat(onSite(id)).isFalse();
	}

	@Test
	void unconfirmedAccountsDoNotHideAPost() throws Exception {
		String id = posted(amina, "Hello");
		for (int i = 0; i < 4; i++) {
			User made = client();
			made.setEmailVerifiedAt(null);
			users.save(made);
			report(made, id).andExpect(status().isCreated());
		}
		assertThat(onSite(id)).isTrue();
	}

	@Test
	void whoMayReportAPost() throws Exception {
		String id = posted(amina, "Hello");
		report(amina, id).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("REPORT_NOT_ALLOWED"));
		report(client, draft(amina, body("Draft", null))).andExpect(status().isNotFound());
		report(client, id).andExpect(status().isCreated());
		deleteAs(amina, MINE + "/posts/" + id).andExpect(status().isOk());
		String reported = caseOf(id);
		getAs(support, CASES + "/" + reported).andExpect(jsonPath("$.data.itemState").value("DELETED"))
			.andExpect(jsonPath("$.data.copies[0].text").value("Hello"));
		postAs(support, CASES + "/" + reported + "/dismiss", "{}").andExpect(status().isOk());
	}

	// ── Blocks ───────────────────────────────────────────────────────────────

	@Test
	void whoeverBlocksSomeoneNoLongerSeesTheirPosts() throws Exception {
		String hers = posted(amina, "Hers");
		String his = posted(client, "His");
		postAs(client, MINE + "/blocks", "{\"postId\":\"" + his + "\"}").andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("BLOCK_NOT_ALLOWED"));
		String block = null;
		for (int i = 0; i < 2; i++) {
			block = read(postAs(client, MINE + "/blocks", "{\"postId\":\"" + hers + "\"}").andExpect(status().isOk())
				.andExpect(jsonPath("$.data.name").value("Amina B.")), "$.data.id");
		}
		assertThat(ids(client, MINE + "/blocks")).containsExactly(block);
		assertThat(ids(client, MINE + "/posts")).containsExactly(his);
		getAs(client, MINE + "/posts/" + hers).andExpect(status().isNotFound());
		assertThat(ids(amina, MINE + "/posts")).as("the other person sees no change").containsExactly(his, hers);

		deleteAs(amina, MINE + "/blocks/" + block).andExpect(status().isNotFound());
		deleteAs(client, MINE + "/blocks/" + block).andExpect(status().isOk());
		assertThat(ids(client, MINE + "/posts")).containsExactly(his, hers);
	}

	// ── The end of an account ────────────────────────────────────────────────

	@Test
	void aSuspendedPersonsPostsLeaveTheSiteAndComeBackWithThem() throws Exception {
		String id = posted(amina, "Hello");
		String clientId = clients.findByUserId(amina.getId()).orElseThrow().getId();
		postAs(admin, "/api/admin/clients/" + clientId + "/suspend", "{}").andExpect(status().isOk());
		assertThat(onSite(id)).isFalse();
		assertThat(ids(null, PUBLIC + "/posts")).isEmpty();
		postAs(admin, "/api/admin/clients/" + clientId + "/reactivate", null).andExpect(status().isOk());
		assertThat(onSite(id)).isTrue();
	}

	@Test
	void aClosedAccountLeavesNothing() throws Exception {
		String hers = posted(amina, "Hers");
		String his = posted(client, "His");
		putAs(client, MINE + "/posts/" + hers + "/like", null).andExpect(status().isOk());
		putAs(amina, MINE + "/posts/" + his + "/like", null).andExpect(status().isOk());
		putAs(amina, MINE + "/groups/hiking/membership", null).andExpect(status().isOk());
		postAs(client, MINE + "/blocks", "{\"postId\":\"" + hers + "\"}").andExpect(status().isOk());

		String clientId = clients.findByUserId(amina.getId()).orElseThrow().getId();
		deleteAs(admin, "/api/admin/clients/" + clientId).andExpect(status().isOk());
		assertThat(ids(null, PUBLIC + "/posts")).containsExactly(his);
		assertThat(post(his).getLikeCount()).isZero();
		for (String collection : List.of(Collections.POST_LIKES, Collections.GROUP_MEMBERS, Collections.USER_BLOCKS)) {
			assertThat(mongo.getCollection(collection).countDocuments()).as(collection).isZero();
		}
	}

	static String group(String slug) {
		return """
				{"slug":"%s","name":{"fr":"Surf","en":"Surf","ar":"الأمواج"},
				 "description":{"fr":"Les vagues","en":"The waves","ar":"الأمواج"},"position":5}""".formatted(slug);
	}
}
