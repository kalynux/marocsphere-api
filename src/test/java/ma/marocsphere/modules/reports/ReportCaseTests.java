package ma.marocsphere.modules.reports;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.database.Collections;
import ma.marocsphere.modules.experiences.models.Experience;
import ma.marocsphere.modules.reports.services.ReportCaseService;
import ma.marocsphere.modules.reviews.models.Review;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.models.UserStatus;
import ma.marocsphere.modules.users.services.UserService;
import ma.marocsphere.support.MovingClock;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

/** What staff read in a case and what each decision does (launch plan P3.4, D-94). */
@Import(MovingClock.Config.class)
class ReportCaseTests extends ReportApiTest {

	@Autowired
	MovingClock clock;

	@Autowired
	ReportCaseService service;

	@Autowired
	UserService accounts;

	@BeforeEach
	void now() {
		clock.reset();
	}

	// ── The story of the plan ────────────────────────────────────────────────

	@Test
	void aReportedReviewIsSeenHiddenAndTheReporterIsTold() throws Exception {
		User author = client();
		String review = reviewOfTheArtisan(author, "An insult");
		reviewOfTheArtisan(client(), "Also visible");
		reported(client, "REVIEW", review);

		decide(support, theCase(), "hide", "Insulting").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.open").value(false))
			.andExpect(jsonPath("$.data.itemState").value("HIDDEN"))
			.andExpect(jsonPath("$.data.decision.action").value("HIDDEN"))
			.andExpect(jsonPath("$.data.decision.reason").value("Insulting"))
			.andExpect(jsonPath("$.data.decision.byUserId").value(support.getId()));

		getAs(null, "/api/public/artisans/" + artisanId() + "/reviews").andExpect(jsonPath("$.data[*].comment", contains("Also visible")));
		assertThat(artisans.findById(artisanId()).orElseThrow().getRatingCount()).as("without the hidden one").isEqualTo(1);
		getAs(author, "/api/client/reviews").andExpect(jsonPath("$.data[0].hiddenReason").value("Insulting"));
		assertThat(outcomes(client)).containsExactly("ACTION_TAKEN");
		getAs(client, "/api/account/notifications").andExpect(jsonPath("$.data[0].data.itemType").value("REVIEW"))
			.andExpect(jsonPath("$.data[0].data.itemId").value(review))
			.andExpect(jsonPath("$.data[0].data.action").doesNotExist())
			.andExpect(jsonPath("$.data[0].category").value("SYSTEM"));
		assertThat(outcomes(author)).isEmpty();
	}

	// ── The decisions ────────────────────────────────────────────────────────

	@Test
	void dismissingLeavesTheItemAndTellsEveryReporter() throws Exception {
		User other = client();
		reported(client, "PRODUCT", productId);
		reported(other, "PRODUCT", productId);
		String id = theCase();
		decide(support, id, "dismiss", "Nothing wrong").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.decision.action").value("DISMISSED"))
			.andExpect(jsonPath("$.data.itemState").value("ON_SITE"));
		assertThat(outcomes(client)).containsExactly("NO_PROBLEM_FOUND");
		assertThat(outcomes(other)).containsExactly("NO_PROBLEM_FOUND");

		for (String action : List.of("dismiss", "hide", "suspend")) {
			decide(admin, id, action, "Again").andExpect(status().isConflict())
				.andExpect(jsonPath("$.error.code").value("REPORT_CASE_DECIDED"));
		}
		getAs(null, "/api/public/products/" + productId).andExpect(status().isOk());
		assertThat(users.findById(artisan.getId()).orElseThrow().getStatus()).isEqualTo(UserStatus.ENABLED);
		assertThat(outcomes(client)).hasSize(1);
	}

	@Test
	void hidingAListingTakesItOffAndTellsItsOwnerWhy() throws Exception {
		reported(client, "EXPERIENCE", experienceId);
		decide(admin, theCase(), "hide", "Not in Marrakech").andExpect(status().isOk());
		getAs(null, "/api/public/experiences/" + experienceId).andExpect(status().isNotFound());
		getAs(guide, "/api/account/notifications").andExpect(jsonPath("$.data[0].kind").value("PROVIDER_LISTING_HIDDEN"))
			.andExpect(jsonPath("$.data[0].data.reason").value("Not in Marrakech"));

		reported(client, "PRODUCT", productId);
		decide(admin, theCase(), "hide", "A copy").andExpect(status().isOk());
		getAs(null, "/api/public/products/" + productId).andExpect(status().isNotFound());
	}

	@Test
	void hidingWhatItsOwnerDeletedMeanwhileOnlyClosesTheCase() throws Exception {
		User author = client();
		String review = reviewOfTheArtisan(author, "An insult");
		reported(client, "REVIEW", review);
		deleteAs(author, "/api/client/reviews/" + review).andExpect(status().isOk());
		String first = theCase();
		getAs(support, CASES + "/" + first).andExpect(jsonPath("$.data.itemState").value("DELETED"))
			.andExpect(jsonPath("$.data.copies[0].text").value("An insult"));
		decide(support, first, "hide", "Insulting").andExpect(status().isOk());

		reported(client, "PRODUCT", productId);
		deleteAs(artisan, "/api/artisan/products/" + productId).andExpect(status().isOk());
		decide(admin, theCase(), "hide", "A copy").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.itemState").value("DELETED"));
		assertThat(outcomes(client)).containsExactly("ACTION_TAKEN", "ACTION_TAKEN");
	}

	@Test
	void onlyListingsAndReviewsCanBeHidden() throws Exception {
		reported(client, "ARTISAN", artisanId());
		String id = theCase();
		decide(admin, id, "hide", "Scam").andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("REPORT_NOT_HIDEABLE"));
		decide(admin, id, "hide", " ").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.reason").exists());
		getAs(admin, CASES + "/" + id).andExpect(jsonPath("$.data.open").value(true));
	}

	@Test
	void suspendingEndsTheAccountsAccessAndTakesItOffTheMarketplace() throws Exception {
		reported(client, "ARTISAN", artisanId());
		decide(support, theCase(), "suspend", "Scam").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.owner.status").value("SUSPENDED"))
			.andExpect(jsonPath("$.data.itemState").value("OFF_SITE"))
			.andExpect(jsonPath("$.data.decision.action").value("SUSPENDED"));
		User suspended = users.findById(artisan.getId()).orElseThrow();
		assertThat(suspended.getStatus()).isEqualTo(UserStatus.SUSPENDED);
		assertThat(suspended.getSuspendedReason()).isEqualTo("Scam");
		getAs(null, "/api/public/products/" + productId).andExpect(status().isNotFound());
		getAs(artisan, "/api/account/me").andExpect(status().isUnauthorized());
		assertThat(outcomes(client)).containsExactly("ACTION_TAKEN");
	}

	@Test
	void suspendingAnAccountClosedMeanwhileOnlyClosesTheCase() throws Exception {
		reported(client, "GUIDE", guideId);
		accounts.closeAndAnonymise(guide.getId());
		decide(support, theCase(), "suspend", null).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.owner.status").value("CLOSED"))
			.andExpect(jsonPath("$.data.owner.name").doesNotExist())
			.andExpect(jsonPath("$.data.decision.action").value("SUSPENDED"));
		assertThat(outcomes(client)).containsExactly("ACTION_TAKEN");
	}

	@Test
	void aSecondCaseAboutTheSamePersonKeepsTheReasonOfTheirSuspension() throws Exception {
		reported(client, "ARTISAN", artisanId());
		reported(client, "PRODUCT", productId);
		String profile = read(getAs(support, CASES + "?itemType=ARTISAN"), "$.data[0].id");
		String product = read(getAs(support, CASES + "?itemType=PRODUCT"), "$.data[0].id");
		decide(support, profile, "suspend", "Scam").andExpect(status().isOk());
		decide(support, product, "suspend", null).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.open").value(false));
		assertThat(users.findById(artisan.getId()).orElseThrow().getSuspendedReason()).isEqualTo("Scam");
		assertThat(outcomes(client)).hasSize(2);
	}

	@Test
	void theCopyHoldsEveryTextVisitorsRead() throws Exception {
		mongo.updateFirst(Query.query(Criteria.where("_id").is(experienceId)),
				new Update().set("meetingPoint", "Pay me in cash at the gate").set("included", List.of("Tea", "Lunch")),
				Experience.class);
		reported(client, "EXPERIENCE", experienceId);
		getAs(support, CASES + "/" + theCase()).andExpect(jsonPath("$.data.copies[0].text",
				allOf(containsString("Pay me in cash at the gate"), containsString("Tea, Lunch"))));
	}

	@Test
	void aReporterWhoClosedTheirAccountIsNotTold() throws Exception {
		User gone = client();
		reported(gone, "PRODUCT", productId);
		reported(client, "PRODUCT", productId);
		accounts.closeAndAnonymise(gone.getId());
		decide(support, theCase(), "dismiss", null).andExpect(status().isOk());
		assertThat(mongo.getCollection(Collections.NOTIFICATIONS)
			.countDocuments(new Document("userId", new ObjectId(gone.getId())))).isZero();
		assertThat(outcomes(client)).hasSize(1);
	}

	@Test
	void twoDecisionsAtTheSameMomentGiveOne() throws Exception {
		reported(client, "ARTISAN", artisanId());
		String id = theCase();
		try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
			Future<Integer> one = pool
				.submit(() -> decide(admin, id, "suspend", "Scam").andReturn().getResponse().getStatus());
			Future<Integer> two = pool
				.submit(() -> decide(support, id, "dismiss", null).andReturn().getResponse().getStatus());
			assertThat(List.of(one.get(), two.get())).containsExactlyInAnyOrder(200, 409);
		}
		boolean suspended = users.findById(artisan.getId()).orElseThrow().getStatus() == UserStatus.SUSPENDED;
		assertThat(outcomes(client)).containsExactly(suspended ? "ACTION_TAKEN" : "NO_PROBLEM_FOUND");
	}

	// ── The queue and the case ───────────────────────────────────────────────

	@Test
	void theQueueHasOneLinePerItemOldestFirst() throws Exception {
		reported(client, "PRODUCT", productId);
		clock.forward(Duration.ofMinutes(1));
		String review = reviewOfTheArtisan(client(), "An insult");
		reported(client, "REVIEW", review);
		clock.forward(Duration.ofMinutes(1));
		report(client(), "PRODUCT", productId, "SCAM", null).andExpect(status().isCreated());

		getAs(support, CASES).andExpect(status().isOk())
			.andExpect(jsonPath("$.meta.total").value(2))
			.andExpect(jsonPath("$.data[*].itemType", contains("PRODUCT", "REVIEW")))
			.andExpect(jsonPath("$.data[0].title").value("Tajine workshop"))
			.andExpect(jsonPath("$.data[0].reportCount").value(2))
			.andExpect(jsonPath("$.data[0].reasons", containsInAnyOrder("OFFENSIVE", "SCAM")))
			.andExpect(jsonPath("$.data[0].owner.userId").value(artisan.getId()))
			.andExpect(jsonPath("$.data[0].owner.name").value("Test ARTISAN"));
		getAs(support, CASES + "?itemType=REVIEW").andExpect(jsonPath("$.data[*].itemId", contains(review)));
		getAs(support, CASES + "?reason=SCAM").andExpect(jsonPath("$.data[*].itemId", contains(productId)));
		getAs(support, CASES + "?ownerUserId=" + artisan.getId()).andExpect(jsonPath("$.meta.total").value(1));
		getAs(support, CASES + "?ownerUserId=nope").andExpect(status().isBadRequest());
		getAs(support, CASES + "?limit=1&page=2").andExpect(jsonPath("$.data[*].itemType", contains("REVIEW")));
		getAs(support, CASES + "?open=false").andExpect(jsonPath("$.meta.total").value(0));

		List<String> ids = read(getAs(support, CASES), "$.data[*].id");
		decide(support, ids.get(0), "dismiss", null).andExpect(status().isOk());
		clock.forward(Duration.ofMinutes(1));
		decide(support, ids.get(1), "dismiss", null).andExpect(status().isOk());
		getAs(support, CASES + "?open=false").andExpect(jsonPath("$.data[*].id", contains(ids.get(1), ids.get(0))))
			.andExpect(jsonPath("$.data[0].decision.action").value("DISMISSED"));
		getAs(support, CASES).andExpect(jsonPath("$.meta.total").value(0));
	}

	@Test
	void theCaseKeepsTheTextAsItWasReported() throws Exception {
		User author = client();
		String review = reviewOfTheArtisan(author, "First insult");
		reported(client, "REVIEW", review);
		reported(client(), "REVIEW", review);
		edit(review, "Second insult");
		reported(artisan, "REVIEW", review);
		edit(review, "All polite now");

		getAs(support, CASES + "/" + theCase()).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.copies[*].text", contains("First insult", "Second insult")))
			.andExpect(jsonPath("$.data.copies[0].rating").value(1))
			.andExpect(jsonPath("$.data.textWithheld").value(false))
			.andExpect(jsonPath("$.data.reports", hasSize(3)))
			.andExpect(jsonPath("$.data.reports[0].reporter.userId").value(client.getId()))
			.andExpect(jsonPath("$.data.reports[0].reporter.email").value(client.getEmail()))
			.andExpect(jsonPath("$.data.reports[0].reason").value("OFFENSIVE"))
			.andExpect(jsonPath("$.data.reports[0].note").value("Please look"))
			.andExpect(jsonPath("$.data.owner.profileId").value(clientId(author)));
	}

	void edit(String review, String comment) {
		mongo.updateFirst(Query.query(Criteria.where("_id").is(review)), Update.update("comment", comment), Review.class);
	}

	// ── The reported conversation ────────────────────────────────────────────

	@Test
	void theConversationIsReadOnlyWhileTheCaseIsOpenAndEachReadingIsRecorded() throws Exception {
		String conversation = conversationWithTheGuide(client);
		write(client, "client", conversation, "How much?");
		String message = write(guide, "guide", conversation, "Pay me in cash");
		reported(client, "MESSAGE", message);
		String id = theCase();

		getAs(support, CASES + "/" + id + "/messages").andExpect(status().isOk())
			.andExpect(jsonPath("$.data[*].body", contains("How much?", "Pay me in cash")))
			.andExpect(jsonPath("$.data[*].reported", contains(false, true)))
			.andExpect(jsonPath("$.data[1].senderRole").value("GUIDE"))
			.andExpect(jsonPath("$.data[1].senderName").value("Test GUIDE"));
		getAs(support, CASES + "/" + id + "/messages?before=" + message)
			.andExpect(jsonPath("$.data[*].body", contains("How much?")));
		getAs(support, CASES + "/" + id).andExpect(jsonPath("$.data.copies[0].text").value("Pay me in cash"));
		getAs(user(Role.ADMIN_DATA), CASES + "/" + id).andExpect(jsonPath("$.data.textWithheld").value(true));
		getAs(client, "/api/client/conversations/" + conversation).andExpect(jsonPath("$.data.unread").value(1));

		List<Document> readings = mongo.getCollection(Collections.AUDIT_LOG)
			.find(new Document("method", "GET"))
			.into(new ArrayList<>());
		assertThat(readings).as("the page of the case too, not the one without the text").hasSize(3).allSatisfy(e -> {
			assertThat(e.get("actorUserId")).isEqualTo(new ObjectId(support.getId()));
			assertThat(e.get("targetId")).isEqualTo(id);
			assertThat(e.getList("permissions", String.class)).contains("REPORTED_CONVERSATIONS_VIEW");
		});

		decide(support, id, "dismiss", null).andExpect(status().isOk());
		getAs(support, CASES + "/" + id + "/messages").andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("REPORT_CASE_DECIDED"));
	}

	@Test
	void onlyAReportedMessageHasAConversation() throws Exception {
		reported(client, "PRODUCT", productId);
		getAs(support, CASES + "/" + theCase() + "/messages").andExpect(status().isNotFound());
		getAs(support, CASES + "/" + theCase()).andExpect(status().isOk());
		assertThat(mongo.getCollection(Collections.AUDIT_LOG).countDocuments()).as("nothing private was read").isZero();
	}

	@Test
	void theDataTeamSeesTheQueueButNoPrivateMessage() throws Exception {
		reported(client, "MESSAGE", write(guide, "guide", conversationWithTheGuide(client), "Pay me in cash"));
		User data = user(Role.ADMIN_DATA);
		String id = theCase();
		getAs(data, CASES).andExpect(status().isOk());
		getAs(data, CASES + "/" + id).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.copies", hasSize(0)))
			.andExpect(jsonPath("$.data.textWithheld").value(true));
		getAs(data, CASES + "/" + id + "/messages").andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.details.permission").value("REPORTED_CONVERSATIONS_VIEW"));
		getAs(support, CASES + "/" + id).andExpect(jsonPath("$.data.copies[0].text").value("Pay me in cash"));
	}

	// ── Who may ──────────────────────────────────────────────────────────────

	@Test
	void eachActionNeedsItsOwnPermissionToo() throws Exception {
		reported(client, "PRODUCT", productId);
		String id = theCase();
		decide(support, id, "hide", "A copy").andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.details.permission").value("CATALOG_MODERATE"));
		support.setPermissionRevocations(List.of("ACCOUNTS_SUSPEND"));
		users.save(support);
		decide(support, id, "suspend", null).andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.details.permission").value("ACCOUNTS_SUSPEND"));
		User data = user(Role.ADMIN_DATA);
		for (String action : List.of("dismiss", "hide", "suspend")) {
			decide(data, id, action, "x").andExpect(status().isForbidden())
				.andExpect(jsonPath("$.error.details.permission").value("REPORTS_HANDLE"));
		}
		getAs(admin, CASES + "/" + id).andExpect(jsonPath("$.data.open").value(true));
	}

	@Test
	void nobodyOutsideTheTeamReadsACase() throws Exception {
		reported(client, "PRODUCT", productId);
		String id = theCase();
		for (User outsider : List.of(client, artisan, guide)) {
			getAs(outsider, CASES).andExpect(status().isForbidden());
			getAs(outsider, CASES + "/" + id).andExpect(status().isForbidden());
			getAs(outsider, CASES + "/" + id + "/messages").andExpect(status().isForbidden());
			decide(outsider, id, "dismiss", null).andExpect(status().isForbidden());
		}
		getAs(null, CASES).andExpect(status().isUnauthorized());
		decide(null, id, "dismiss", null).andExpect(status().isUnauthorized());
		getAs(admin, CASES + "/nope").andExpect(status().isNotFound());
		getAs(admin, CASES + "/" + new ObjectId()).andExpect(status().isNotFound());
	}

	// ── What is erased ───────────────────────────────────────────────────────

	@Test
	void theTextsAreErasedTwelveMonthsAfterTheDecision() throws Exception {
		String review = reviewOfTheArtisan(client(), "An insult");
		reported(client, "REVIEW", review);
		reported(client, "PRODUCT", productId);
		String decided = read(getAs(support, CASES + "?itemType=REVIEW"), "$.data[0].id");
		decide(support, decided, "dismiss", "Only rude").andExpect(status().isOk());

		clock.forward(Duration.ofDays(364));
		assertThat(service.erase(clock.instant())).isZero();
		clock.forward(Duration.ofDays(3));
		assertThat(service.erase(clock.instant())).isEqualTo(1);
		assertThat(service.erase(clock.instant())).as("once").isZero();

		getAs(support, CASES + "/" + decided).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.copies", hasSize(0)))
			.andExpect(jsonPath("$.data.erasedAt").exists())
			.andExpect(jsonPath("$.data.reports[0].note").doesNotExist())
			.andExpect(jsonPath("$.data.reports[0].reason").value("OFFENSIVE"))
			.andExpect(jsonPath("$.data.decision.reason").doesNotExist())
			.andExpect(jsonPath("$.data.decision.action").value("DISMISSED"));
		getAs(support, CASES + "?itemType=PRODUCT").andExpect(jsonPath("$.data[0].title").value("Tajine workshop"));
	}
}
