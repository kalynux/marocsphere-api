package ma.marocsphere.modules.reports;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.database.Collections;
import ma.marocsphere.modules.catalog.models.Product;
import ma.marocsphere.modules.reports.models.ReportCase;
import ma.marocsphere.modules.users.models.User;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

/** Who may report what, and how reports gather in one case per item (launch plan P3.4, D-94). */
class ReportTests extends ReportApiTest {

	@Test
	void aClientReportsEveryKindOfItem() throws Exception {
		String review = reviewOfTheArtisan(client(), "An insult");
		String message = write(guide, "guide", conversationWithTheGuide(client), "Pay me in cash");
		for (String[] item : List.of(new String[] { "PRODUCT", productId }, new String[] { "EXPERIENCE", experienceId },
				new String[] { "ARTISAN", artisanId() }, new String[] { "GUIDE", guideId },
				new String[] { "REVIEW", review }, new String[] { "MESSAGE", message })) {
			report(client, item[0], item[1], "SCAM", " Look at this ").andExpect(status().isCreated())
				.andExpect(jsonPath("$.data.itemType").value(item[0]))
				.andExpect(jsonPath("$.data.itemId").value(item[1]))
				.andExpect(jsonPath("$.data.reason").value("SCAM"))
				.andExpect(jsonPath("$.data.note").value("Look at this"))
				.andExpect(jsonPath("$.data.createdAt").exists());
		}
		assertThat(cases()).hasSize(6);
	}

	@Test
	void artisansAndGuidesReportToo() throws Exception {
		reported(artisan, "REVIEW", reviewOfTheArtisan(client, "An insult"));
		reported(guide, "MESSAGE", write(client, "client", conversationWithTheGuide(client), "An insult"));
		reported(guide, "PRODUCT", productId);
	}

	@Test
	void nobodyReportsTheirOwnItem() throws Exception {
		refused(client, "REVIEW", reviewOfTheArtisan(client, "Mine"));
		refused(client, "MESSAGE", write(client, "client", conversationWithTheGuide(client), "Hello"));
		refused(artisan, "PRODUCT", productId);
		refused(artisan, "ARTISAN", artisanId());
		refused(guide, "EXPERIENCE", experienceId);
		refused(guide, "GUIDE", guideId);
		assertThat(cases()).isEmpty();
	}

	void refused(User as, String type, String id) throws Exception {
		report(as, type, id, "SPAM", null).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("REPORT_NOT_ALLOWED"));
	}

	@Test
	void onlyWhatThePersonSeesCanBeReported() throws Exception {
		String hiddenReview = reviewOfTheArtisan(client(), "Hidden");
		postAs(admin, "/api/admin/reviews/" + hiddenReview + "/hide", "{\"reason\":\"x\"}").andExpect(status().isOk());
		String others = write(guide, "guide", conversationWithTheGuide(client()), "Private");
		String supportChat = read(postAs(client, "/api/account/support/conversations", null), "$.data.id");
		String toSupport = read(postAs(client, "/api/account/support/conversations/" + supportChat + "/messages",
				"{\"body\":\"Help\"}").andExpect(status().isCreated()), "$.data.id");
		mongo.updateFirst(Query.query(Criteria.where("_id").is(productId)), Update.update("status", "DRAFT"),
				Product.class);

		missing("REVIEW", hiddenReview);
		missing("MESSAGE", others);
		missing("MESSAGE", toSupport);
		missing("PRODUCT", productId);
		for (String type : List.of("PRODUCT", "EXPERIENCE", "ARTISAN", "GUIDE", "REVIEW", "MESSAGE")) {
			missing(type, new ObjectId().toHexString());
			missing(type, "nope");
		}
		assertThat(cases()).isEmpty();
	}

	void missing(String type, String id) throws Exception {
		report(client(), type, id, "SPAM", null).andExpect(status().isNotFound());
	}

	@Test
	void aReasonIsNeededAndOtherNeedsANote() throws Exception {
		report(client, "PRODUCT", productId, "OTHER", "  ").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.note").exists());
		report(client, "PRODUCT", productId, "SPAM", "x".repeat(1001)).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.note").exists());
		postAs(client, "/api/account/reports", "{}").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.itemType").exists())
			.andExpect(jsonPath("$.error.details.fields.itemId").exists())
			.andExpect(jsonPath("$.error.details.fields.reason").exists());
		report(client, "PRODUCT", productId, "BORING", null).andExpect(status().isBadRequest());
		report(client, "PRODUCT", productId, "OTHER", "It is mine").andExpect(status().isCreated());
	}

	@Test
	void onlyClientsArtisansAndGuidesReport() throws Exception {
		report(null, "PRODUCT", productId, "SPAM", null).andExpect(status().isUnauthorized());
		for (Role role : List.of(Role.SUPPORT, Role.ADMIN, Role.ADMIN_DATA, Role.SUPER_ADMIN)) {
			report(user(role), "PRODUCT", productId, "SPAM", null).andExpect(status().isForbidden());
		}
	}

	@Test
	void oneOpenReportPerPersonAndItemAndOneCasePerItem() throws Exception {
		reported(client, "PRODUCT", productId);
		report(client, "PRODUCT", productId, "SCAM", null).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("REPORT_ALREADY_OPEN"));
		reported(client(), "PRODUCT", productId);
		assertThat(cases()).hasSize(1);
		assertThat(cases().getFirst().getList("reports", Document.class)).hasSize(2);

		decide(support, theCase(), "dismiss", null).andExpect(status().isOk());
		reported(client, "PRODUCT", productId);
		assertThat(cases()).as("a new case after the decision").hasSize(2);
	}

	@Test
	void reportsSentTogetherGatherInOneCaseAndEachPersonCountsOnce() throws Exception {
		User other = client();
		List<Callable<Integer>> calls = new ArrayList<>();
		for (User who : List.of(client, client, client, other, other, guide)) {
			calls.add(() -> report(who, "PRODUCT", productId, "SPAM", null).andReturn().getResponse().getStatus());
		}
		List<Integer> answers = new ArrayList<>();
		try (ExecutorService pool = Executors.newFixedThreadPool(calls.size())) {
			for (Future<Integer> f : pool.invokeAll(calls)) {
				answers.add(f.get());
			}
		}
		assertThat(answers).containsExactlyInAnyOrder(201, 201, 201, 409, 409, 409);
		assertThat(cases()).hasSize(1);
		assertThat(cases().getFirst().getList("reports", Document.class)).hasSize(3);
		assertThat(cases().getFirst().getInteger("reportCount")).isEqualTo(3);
	}

	@Test
	void aCaseStopsAt200Reports() throws Exception {
		reported(client(), "PRODUCT", productId);
		List<Document> crowd = new ArrayList<>();
		for (int i = 1; i < ReportCase.MAX_REPORTS; i++) {
			crowd.add(new Document("reporterUserId", new ObjectId()).append("reason", "SPAM"));
		}
		mongo.getCollection(Collections.REPORT_CASES)
			.updateOne(new Document(), new Document("$push", new Document("reports", new Document("$each", crowd))));
		report(client, "PRODUCT", productId, "SPAM", null).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("REPORT_LIMIT_REACHED"));
	}
}
