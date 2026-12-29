package ma.marocsphere.modules.community;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.database.migrations.M0028Community;
import ma.marocsphere.support.Pictures;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockMultipartFile;

/** The interest groups: the eight first ones, joining, posting in them, and what staff do (launch plan P6.1, D-103). */
class InterestGroupTests extends CommunityApiTest {

	@Test
	void eightGroupsAreThereFromTheStart() throws Exception {
		getAs(null, PUBLIC + "/groups").andExpect(status().isOk()).andExpect(jsonPath("$.data.length()").value(8))
			.andExpect(jsonPath("$.data[0].slug").value("hiking"))
			.andExpect(jsonPath("$.data[0].id").value(M0028Community.groupId(1).toHexString()))
			.andExpect(jsonPath("$.data[0].name.fr").value("Randonnée et nature"))
			.andExpect(jsonPath("$.data[0].name.ar").exists())
			.andExpect(jsonPath("$.data[0].memberCount").value(0))
			.andExpect(jsonPath("$.data[0].joined").value(false));
		mongo.getCollection(Collections.SCHEMA_MIGRATIONS).deleteOne(new Document("name", "0028-community"));
		assertThat(migrations.up(false).applied()).containsExactly("0028-community");
		assertThat(mongo.getCollection(Collections.INTEREST_GROUPS).countDocuments()).as("run twice").isEqualTo(8);
	}

	@Test
	void joiningAndLeaving() throws Exception {
		for (int i = 0; i < 2; i++) {
			putAs(amina, MINE + "/groups/food/membership", null).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.joined").value(true))
				.andExpect(jsonPath("$.data.memberCount").value(1));
		}
		assertThat(ids(amina, MINE + "/groups?joined=true")).containsExactly(groupId("food"));
		getAs(client, MINE + "/groups/food").andExpect(jsonPath("$.data.joined").value(false))
			.andExpect(jsonPath("$.data.memberCount").value(1));
		deleteAs(amina, MINE + "/groups/food/membership").andExpect(jsonPath("$.data.joined").value(false))
			.andExpect(jsonPath("$.data.memberCount").value(0));
		putAs(amina, MINE + "/groups/nope/membership", null).andExpect(status().isNotFound());
		putAs(guide, MINE + "/groups/food/membership", null).andExpect(status().isForbidden());
	}

	@Test
	void onlyMembersPostInAGroupAndTheirFeedShowsIt() throws Exception {
		String food = groupId("food");
		create(amina, body("Harira", food)).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("GROUP_NOT_JOINED"));
		putAs(amina, MINE + "/groups/food/membership", null).andExpect(status().isOk());
		String inGroup = postedAs(amina, body("Harira", food));
		String outside = posted(amina, "Elsewhere");

		getAs(null, PUBLIC + "/posts/" + inGroup).andExpect(jsonPath("$.data.group.slug").value("food"));
		assertThat(ids(null, PUBLIC + "/posts?groupId=" + food)).containsExactly(inGroup);
		assertThat(ids(null, PUBLIC + "/posts?groupId=food")).containsExactly(inGroup);
		getAs(null, PUBLIC + "/groups/food").andExpect(jsonPath("$.data.postCount").value(1));
		assertThat(ids(client, MINE + "/posts?scope=MY_GROUPS")).isEmpty();
		putAs(client, MINE + "/groups/food/membership", null).andExpect(status().isOk());
		assertThat(ids(client, MINE + "/posts?scope=MY_GROUPS")).containsExactly(inGroup);
		assertThat(ids(client, MINE + "/posts")).containsExactly(outside, inGroup);

		String draft = draft(amina, body("Later", food));
		deleteAs(amina, MINE + "/groups/food/membership").andExpect(status().isOk());
		publish(amina, draft).andExpect(status().isConflict());
	}

	@Test
	void staffCreateChangeAndArchiveAGroup() throws Exception {
		String body = CommunityModerationTests.group("surf");
		String id = read(postAs(admin, STAFF + "/groups", body).andExpect(status().isCreated()), "$.data.id");
		postAs(admin, STAFF + "/groups", body).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("GROUP_EXISTS"));
		postAs(admin, STAFF + "/groups", CommunityModerationTests.group("Not a slug")).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.slug").exists());
		postAs(admin, STAFF + "/groups", "{\"slug\":\"x\",\"name\":{\"fr\":\"X\"},\"position\":1}")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields['name.ar']").exists())
			.andExpect(jsonPath("$.error.details.fields.description").exists());
		assertThat(ids(null, PUBLIC + "/groups")).as("its position is 5").startsWith(id);

		putAs(amina, MINE + "/groups/surf/membership", null).andExpect(status().isOk());
		String post = postedAs(amina, body("Waves", id));
		putAs(admin, STAFF + "/groups/" + id, """
				{"name":{"fr":"Glisse","en":"Surfing","ar":"الأمواج"},
				 "description":{"fr":"a","en":"b","ar":"c"},"position":500}""").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.memberCount").value(1))
			.andExpect(jsonPath("$.data.slug").value("surf"));
		assertThat(ids(null, PUBLIC + "/groups")).endsWith(id);

		postAs(admin, STAFF + "/groups/" + id + "/archive", null).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.archivedAt").exists());
		getAs(null, PUBLIC + "/groups/surf").andExpect(status().isNotFound());
		getAs(null, PUBLIC + "/posts/" + post).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.group").doesNotExist());
		List<String> all = ids(support, STAFF + "/groups");
		assertThat(all).hasSize(9).endsWith(id);
		postAs(admin, STAFF + "/groups/" + id + "/restore", null).andExpect(status().isOk());
		getAs(amina, MINE + "/groups/surf").andExpect(jsonPath("$.data.joined").value(true));
	}

	@Test
	void aGroupHasACoverOrNone() throws Exception {
		String path = STAFF + "/groups/" + groupId("food") + "/cover";
		MockMultipartFile file = new MockMultipartFile("file", "a.png", "image/png", Pictures.png(60, 40));
		for (int i = 0; i < 2; i++) {
			call(multipart(HttpMethod.PUT, path).file(file), admin).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.cover.card.url").exists());
		}
		getAs(null, PUBLIC + "/groups/food").andExpect(jsonPath("$.data.cover.page.width").value(60));
		call(multipart(HttpMethod.PUT, path).file(file), support).andExpect(status().isForbidden());
		deleteAs(admin, path).andExpect(status().isOk()).andExpect(jsonPath("$.data.cover").doesNotExist());
	}
}
