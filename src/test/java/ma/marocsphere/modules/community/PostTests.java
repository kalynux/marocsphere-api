package ma.marocsphere.modules.community;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import ma.marocsphere.config.StorageProperties;
import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.images.Photo;
import ma.marocsphere.modules.community.jobs.CommunityJobs;
import ma.marocsphere.modules.community.models.Post;
import ma.marocsphere.modules.landmarks.models.Landmark;
import ma.marocsphere.modules.users.models.User;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

/** Writing, reading, liking and deleting posts (launch plan P6.1, D-103). */
class PostTests extends CommunityApiTest {

	@Autowired
	StorageProperties storage;

	@Autowired
	CommunityJobs jobs;

	// ── Write ────────────────────────────────────────────────────────────────

	@Test
	void aDraftIsItsAuthorsOnlyUntilItIsPublished() throws Exception {
		String id = draft(amina, body(" A morning in Fès ", null));
		assertThat(ids(null, PUBLIC + "/posts")).isEmpty();
		getAs(null, PUBLIC + "/posts/" + id).andExpect(status().isNotFound());
		getAs(client, MINE + "/posts/mine/" + id).andExpect(status().isNotFound());
		getAs(amina, MINE + "/posts/mine/" + id).andExpect(jsonPath("$.data.status").value("DRAFT"))
			.andExpect(jsonPath("$.data.text").value("A morning in Fès"));

		publish(amina, id).andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("PUBLISHED"))
			.andExpect(jsonPath("$.data.publishedAt").exists());
		getAs(null, PUBLIC + "/posts/" + id).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.text").value("A morning in Fès"))
			.andExpect(jsonPath("$.data.author.name").value("Amina B."))
			.andExpect(jsonPath("$.data.likeCount").value(0))
			.andExpect(jsonPath("$.data.liked").value(false))
			.andExpect(jsonPath("$.data.mine").value(false))
			.andExpect(content().string(not(containsString(amina.getId()))))
			.andExpect(content().string(not(containsString("Bennani"))))
			.andExpect(content().string(not(containsString(amina.getEmail()))));
		getAs(amina, MINE + "/posts/" + id).andExpect(jsonPath("$.data.mine").value(true));
	}

	@Test
	void whatIsPublishedIsNeverChanged() throws Exception {
		String id = posted(amina, "Before");
		putAs(amina, MINE + "/posts/" + id, body("After", null)).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("POST_ALREADY_PUBLISHED"));
		publish(amina, id).andExpect(status().isConflict());
		photo(amina, id).andExpect(status().isConflict());
		assertThat(post(id).getText()).isEqualTo("Before");
	}

	@Test
	void anEmptyPostStaysADraftAndAPhotoIsEnough() throws Exception {
		String id = draft(amina, body("  ", null));
		publish(amina, id).andExpect(status().isConflict()).andExpect(jsonPath("$.error.code").value("POST_EMPTY"));
		photo(amina, id).andExpect(status().isCreated()).andExpect(jsonPath("$.data.sizes.card.url").exists());
		publish(amina, id).andExpect(status().isOk());
		getAs(null, PUBLIC + "/posts/" + id).andExpect(jsonPath("$.data.images.length()").value(1))
			.andExpect(content().string(not(containsString("originals"))));
	}

	@Test
	void tenPhotosAtMostInTheOrderChosen() throws Exception {
		String id = draft(amina, body(null, null));
		List<String> images = new ArrayList<>();
		for (int i = 0; i < 10; i++) {
			images.add(read(photo(amina, id).andExpect(status().isCreated()), "$.data.id"));
		}
		photo(amina, id).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("POST_IMAGE_LIMIT_REACHED"));
		deleteAs(amina, MINE + "/posts/" + id + "/images/" + images.removeFirst()).andExpect(status().isOk());
		java.util.Collections.reverse(images);
		putAs(amina, MINE + "/posts/" + id + "/images/order", "{\"imageIds\":[\"" + String.join("\",\"", images) + "\"]}")
			.andExpect(status().isOk());
		List<String> kept = read(getAs(amina, MINE + "/posts/mine/" + id), "$.data.images[*].id");
		assertThat(kept).isEqualTo(images);
		photo(client, id).andExpect(status().isNotFound());
	}

	@Test
	void onlyTravellersWithAConfirmedAddressWrite() throws Exception {
		create(null, body("Hello", null)).andExpect(status().isUnauthorized());
		for (User other : List.of(artisan, guide, support, admin)) {
			create(other, body("Hello", null)).andExpect(status().isForbidden());
		}
		String id = draft(amina, body("Hello", null));
		amina.setEmailVerifiedAt(null);
		users.save(amina);
		create(amina, body("Hello", null)).andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("EMAIL_NOT_VERIFIED"));
		publish(amina, id).andExpect(status().isForbidden());
	}

	@Test
	void theTextAndTheTagsHaveLimits() throws Exception {
		create(amina, body("x".repeat(2001), null)).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.text").exists());
		String guideTag = "GUIDE:" + guideId;
		create(amina, body("Hi", null, guideTag, guideTag, guideTag, guideTag, guideTag, guideTag))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.tags").exists());
		create(amina, body("Hi", null, "GUIDE:nope")).andExpect(status().isBadRequest());
		create(amina, body("Hi", null, "GUIDE:" + new ObjectId())).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.tags").exists());
		create(amina, "{\"text\":\"Hi\",\"tags\":[null]}").andExpect(status().isBadRequest());
	}

	// ── Tags ─────────────────────────────────────────────────────────────────

	@Test
	void aPostPointsAtWhatIsOnTheSite() throws Exception {
		Landmark bahia = new Landmark();
		bahia.setName("Palais de la Bahia");
		String landmark = mongo.save(bahia).getId();
		String artisanId = artisans.findByUserId(artisan.getId()).orElseThrow().getId();
		String id = postedAs(amina, body("A great day", null, "LANDMARK:" + landmark, "GUIDE:" + guideId,
				"ARTISAN:" + artisanId, "EXPERIENCE:" + experienceId, "GUIDE:" + guideId));
		getAs(null, PUBLIC + "/posts/" + id).andExpect(jsonPath("$.data.tags.length()").value(4))
			.andExpect(jsonPath("$.data.tags[0].title").value("Palais de la Bahia"))
			.andExpect(jsonPath("$.data.tags[1].title").value("Test GUIDE"))
			.andExpect(jsonPath("$.data.tags[3].title").value("Médina walk"))
			.andExpect(jsonPath("$.data.tags[3].id").value(experienceId));

		assertThat(ids(null, PUBLIC + "/posts?tagType=GUIDE&tagId=" + guideId)).containsExactly(id);
		assertThat(ids(null, PUBLIC + "/posts?tagType=GUIDE&tagId=" + new ObjectId())).isEmpty();
		getAs(null, PUBLIC + "/posts?tagType=GUIDE").andExpect(status().isBadRequest());

		postAs(admin, "/api/admin/experiences/" + experienceId + "/hide", "{\"reason\":\"x\"}").andExpect(status().isOk());
		getAs(null, PUBLIC + "/posts/" + id).andExpect(jsonPath("$.data.tags.length()").value(3));
	}

	@Test
	void aTripIsOnesOwnAndSharedFirst() throws Exception {
		String trip = read(postAs(amina, "/api/client/itineraries", "{\"title\":\"Seven days\",\"days\":[]}"), "$.data.id");
		create(amina, body("My trip", null, "ITINERARY:" + trip)).andExpect(status().isBadRequest());
		String token = read(postAs(amina, "/api/client/itineraries/" + trip + "/share", null).andExpect(status().isOk()),
				"$.data.shareToken");
		create(client, body("Not mine", null, "ITINERARY:" + trip)).andExpect(status().isBadRequest());
		String id = postedAs(amina, body("My trip", null, "ITINERARY:" + trip));
		getAs(null, PUBLIC + "/posts/" + id).andExpect(jsonPath("$.data.tags[0].title").value("Seven days"))
			.andExpect(jsonPath("$.data.tags[0].shareToken").value(token));

		deleteAs(amina, "/api/client/itineraries/" + trip + "/share").andExpect(status().isOk());
		getAs(null, PUBLIC + "/posts/" + id).andExpect(jsonPath("$.data.tags").isEmpty());
	}

	// ── Read ─────────────────────────────────────────────────────────────────

	@Test
	void theFeedIsTheNewestFirstInPages() throws Exception {
		String first = posted(amina, "One");
		String second = posted(client, "Two");
		String third = posted(amina, "Three");
		assertThat(ids(null, PUBLIC + "/posts")).containsExactly(third, second, first);
		getAs(null, PUBLIC + "/posts?page=2&limit=2").andExpect(jsonPath("$.meta.total").value(3))
			.andExpect(jsonPath("$.data[0].id").value(first));
		assertThat(ids(amina, MINE + "/posts/mine")).containsExactly(third, first);
		assertThat(ids(amina, MINE + "/posts/mine?status=DRAFT")).isEmpty();
	}

	// ── Likes ────────────────────────────────────────────────────────────────

	@Test
	void aLikeCountsOncePerPerson() throws Exception {
		String id = posted(amina, "Like me");
		for (int i = 0; i < 2; i++) {
			putAs(client, MINE + "/posts/" + id + "/like", null).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.liked").value(true))
				.andExpect(jsonPath("$.data.likeCount").value(1));
		}
		getAs(client, MINE + "/posts").andExpect(jsonPath("$.data[0].liked").value(true));
		getAs(amina, MINE + "/posts").andExpect(jsonPath("$.data[0].liked").value(false))
			.andExpect(jsonPath("$.data[0].likeCount").value(1));
		for (int i = 0; i < 2; i++) {
			deleteAs(client, MINE + "/posts/" + id + "/like").andExpect(status().isOk())
				.andExpect(jsonPath("$.data.liked").value(false))
				.andExpect(jsonPath("$.data.likeCount").value(0));
		}
		putAs(artisan, MINE + "/posts/" + id + "/like", null).andExpect(status().isForbidden());
		putAs(client, MINE + "/posts/" + draft(amina, body("Draft", null)) + "/like", null).andExpect(status().isNotFound());
	}

	@Test
	void likesAtTheSameMomentAllCount() throws Exception {
		String id = posted(amina, "Popular");
		List<User> fans = List.of(client, client(), client(), client());
		List<Callable<Integer>> calls = new ArrayList<>();
		for (User fan : fans) {
			for (int i = 0; i < 2; i++) {
				calls.add(() -> putAs(fan, MINE + "/posts/" + id + "/like", null).andReturn().getResponse().getStatus());
			}
		}
		try (ExecutorService pool = Executors.newFixedThreadPool(calls.size())) {
			for (Future<Integer> f : pool.invokeAll(calls)) {
				assertThat(f.get()).isEqualTo(200);
			}
		}
		assertThat(post(id).getLikeCount()).isEqualTo(4);
		assertThat(mongo.getCollection(Collections.POST_LIKES).countDocuments()).isEqualTo(4);
	}

	// ── Delete ───────────────────────────────────────────────────────────────

	@Test
	void deletingAPostTakesItsLikesAndItsPhotos() throws Exception {
		String id = draft(amina, body("Goodbye", null));
		photo(amina, id).andExpect(status().isCreated());
		publish(amina, id).andExpect(status().isOk());
		putAs(client, MINE + "/posts/" + id + "/like", null).andExpect(status().isOk());
		Photo photo = post(id).getImages().getFirst().photo();
		assertThat(fileOf(photo.original())).exists();

		deleteAs(client, MINE + "/posts/" + id).andExpect(status().isNotFound());
		deleteAs(amina, MINE + "/posts/" + id).andExpect(status().isOk());
		getAs(null, PUBLIC + "/posts/" + id).andExpect(status().isNotFound());
		assertThat(mongo.getCollection(Collections.POST_LIKES).countDocuments()).isZero();
		assertThat(Files.exists(fileOf(photo.original()))).isFalse();
		assertThat(Files.exists(fileOf(photo.full().key()))).isFalse();
	}

	@Test
	void aForgottenDraftGoesAfterAWeek() throws Exception {
		String old = draft(amina, body("Old", null));
		String recent = draft(amina, body("Recent", null));
		String published = posted(amina, "Published");
		for (String id : List.of(old, published)) {
			mongo.updateFirst(Query.query(Criteria.where("_id").is(id)),
					Update.update("updatedAt", Instant.now().minus(Duration.ofDays(8))), Post.class);
		}
		jobs.deleteForgottenDrafts(Instant.now());
		assertThat(ids(amina, MINE + "/posts/mine")).containsExactlyInAnyOrder(recent, published);
	}

	// ── Limits ───────────────────────────────────────────────────────────────

	@Test
	void tenPostsAnHour() throws Exception {
		for (int i = 0; i < 10; i++) {
			draft(amina, body("Post " + i, null));
		}
		create(amina, body("One more", null)).andExpect(status().isTooManyRequests());
		create(user(Role.CLIENT), body("Another person", null)).andExpect(status().isCreated());
	}

	Path fileOf(String key) {
		return Path.of(storage.localDir()).resolve(key);
	}
}
