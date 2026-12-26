package ma.marocsphere.modules.experiences;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.modules.bookings.BookingApiTest;
import ma.marocsphere.modules.experiences.models.Experience;
import ma.marocsphere.modules.experiences.models.ExperienceCategory;
import ma.marocsphere.modules.guides.models.Guide;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.support.SimultaneousSaves;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.test.web.servlet.ResultActions;

/** Staff see every experience, hide one with a reason and show it again (launch plan P1.9, D-80). */
class ExperienceModerationTests extends BookingApiTest {

	static final String REASON = "Le lieu de rendez-vous n'existe pas.";

	static final String FORM = """
			{"title":"Médina walk, corrected","category":"CULTURAL","city":"Marrakech","meetingPoint":"Koutoubia",
			 "durationMinutes":180,"maxParticipants":8,"pricePerPerson":30000}""";

	@Autowired
	ConfigurableApplicationContext context;

	User admin;

	@BeforeEach
	void aModerator() {
		admin = user(Role.ADMIN);
	}

	ResultActions hide(User as, String id, String reason) throws Exception {
		return postAs(as, "/api/admin/experiences/" + id + "/hide", "{\"reason\":\"%s\"}".formatted(reason));
	}

	ResultActions unhide(User as, String id) throws Exception {
		return postAs(as, "/api/admin/experiences/" + id + "/unhide", null);
	}

	@Test
	void aHiddenExperienceIsGoneFromEverythingAVisitorReadsUntilShownAgain() throws Exception {
		String page = "/api/public/experiences/" + experienceId;
		postAs(client, "/api/client/favorites", "{\"itemType\":\"EXPERIENCE\",\"itemId\":\"" + experienceId + "\"}")
			.andExpect(status().isCreated());
		getAs(null, page).andExpect(status().isOk());

		hide(admin, experienceId, REASON).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.hiddenReason").value(REASON))
			.andExpect(jsonPath("$.data.hiddenBy").value(admin.getId()))
			.andExpect(jsonPath("$.data.status").value("PUBLISHED"))
			.andExpect(jsonPath("$.data.onMarketplace").value(false));
		getAs(null, page).andExpect(status().isNotFound());
		getAs(null, "/api/public/experiences").andExpect(jsonPath("$.data", hasSize(0)));
		getAs(null, "/api/public/guides/" + guideId + "/experiences").andExpect(jsonPath("$.data", hasSize(0)));
		getAs(null, "/api/public/offerings/EXPERIENCE/" + experienceId + "/slots?from=" + day + "&to=" + day)
			.andExpect(status().isNotFound());
		book(client, "EXPERIENCE", experienceId, at("09:00"), 1, null).andExpect(status().isNotFound());
		getAs(client, "/api/client/favorites").andExpect(jsonPath("$.data[0].available").value(false));
		getAs(admin, "/api/admin/stats").andExpect(jsonPath("$.data.marketplace.experiencesPublished").value(0));

		unhide(admin, experienceId).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.hiddenAt").doesNotExist())
			.andExpect(jsonPath("$.data.hiddenReason").doesNotExist())
			.andExpect(jsonPath("$.data.hiddenBy").doesNotExist())
			.andExpect(jsonPath("$.data.onMarketplace").value(true));
		getAs(null, page).andExpect(status().isOk());
	}

	@Test
	void aBookingAlreadyMadeGoesOn() throws Exception {
		String id = bookAndPay(client, "EXPERIENCE", experienceId, at("09:00"), 2, null);
		hide(admin, experienceId, REASON).andExpect(status().isOk());
		postAs(guide, "/api/guide/reservations/" + id + "/accept", null).andExpect(status().isOk());
		getAs(client, "/api/client/reservations/" + id).andExpect(jsonPath("$.data.status").value("CONFIRMED"));
	}

	@Test
	void supportAndTheDataTeamSeeAdminsModerate() throws Exception {
		String one = "/api/admin/experiences/" + experienceId;
		for (Role role : List.of(Role.SUPPORT, Role.ADMIN_DATA)) {
			User staff = user(role);
			getAs(staff, "/api/admin/experiences").andExpect(status().isOk());
			getAs(staff, one).andExpect(status().isOk());
			hide(staff, experienceId, REASON).andExpect(status().isForbidden());
			unhide(staff, experienceId).andExpect(status().isForbidden());
		}
		for (User outsider : List.of(client, artisan, guide)) {
			getAs(outsider, "/api/admin/experiences").andExpect(status().isForbidden());
			getAs(outsider, one).andExpect(status().isForbidden());
			hide(outsider, experienceId, REASON).andExpect(status().isForbidden());
			unhide(outsider, experienceId).andExpect(status().isForbidden());
		}
		getAs(null, "/api/admin/experiences").andExpect(status().isUnauthorized());
		getAs(null, one).andExpect(status().isUnauthorized());
		hide(null, experienceId, REASON).andExpect(status().isUnauthorized());
		unhide(null, experienceId).andExpect(status().isUnauthorized());
	}

	@Test
	void theListFiltersEveryExperienceThatIsNotDeleted() throws Exception {
		User other = user(Role.GUIDE);
		String otherId = guides.save(new Guide(other.getId(), "Fès", List.of("ar"))).getId();
		Experience e = new Experience(otherId, false);
		e.setTitle("Atlas trek");
		e.setDescription("Deux jours");
		e.setCategory(ExperienceCategory.NATURE);
		String trek = experiences.save(e).getId();
		Experience d = new Experience(otherId, false);
		d.setTitle("Gone");
		String gone = experiences.save(d).getId();
		deleteAs(other, "/api/guide/experiences/" + gone).andExpect(status().isOk());
		hide(admin, experienceId, REASON).andExpect(status().isOk());

		getAs(admin, "/api/admin/experiences").andExpect(status().isOk())
			.andExpect(jsonPath("$.meta.total").value(2))
			.andExpect(jsonPath("$.data[*].id", contains(trek, experienceId)))
			.andExpect(jsonPath("$.data[0].guide.id").value(otherId))
			.andExpect(jsonPath("$.data[0].guideListed").value(false))
			.andExpect(jsonPath("$.data[1].hiddenReason").value(REASON));
		Map<String, String> found = Map.of("status=DRAFT", trek, "status=PUBLISHED", experienceId, "guideId=" + otherId, trek,
				"category=NATURE", trek, "hidden=true", experienceId, "hidden=false", trek, "q=MÉDINA", experienceId, "q=jours",
				trek);
		for (Map.Entry<String, String> f : found.entrySet()) {
			getAs(admin, "/api/admin/experiences?" + f.getKey()).andExpect(status().isOk())
				.andExpect(jsonPath("$.data[*].id", contains(f.getValue())))
				.andExpect(jsonPath("$.meta.total").value(1));
		}
		getAs(admin, "/api/admin/experiences?guideId=nope").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.guideId").exists());

		getAs(admin, "/api/admin/experiences/" + gone).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.deletedAt").exists());
		hide(admin, gone, REASON).andExpect(status().isConflict());
		unhide(admin, gone).andExpect(status().isConflict());
		getAs(admin, "/api/admin/experiences/nope").andExpect(status().isNotFound());
	}

	@Test
	void theGuideReadsWhyIsToldAndCannotPublishUntilItIsShownAgain() throws Exception {
		hide(admin, experienceId, " ").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.reason").exists());
		hide(admin, experienceId, REASON).andExpect(status().isOk());
		String own = "/api/guide/experiences/" + experienceId;
		getAs(guide, own).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.hiddenReason").value(REASON))
			.andExpect(jsonPath("$.data.hiddenAt").exists())
			.andExpect(jsonPath("$.data.hiddenBy").doesNotExist())
			.andExpect(jsonPath("$.data.onMarketplace").value(false));
		getAs(guide, "/api/account/notifications").andExpect(jsonPath("$.data", hasSize(1)))
			.andExpect(jsonPath("$.data[0].kind").value("PROVIDER_LISTING_HIDDEN"))
			.andExpect(jsonPath("$.data[0].data.listingType").value("EXPERIENCE"))
			.andExpect(jsonPath("$.data[0].data.title").value("Médina walk"))
			.andExpect(jsonPath("$.data[0].data.reason").value(REASON))
			.andExpect(jsonPath("$.data[0].refType").value("EXPERIENCE"))
			.andExpect(jsonPath("$.data[0].refId").value(experienceId));

		putAs(guide, own, FORM).andExpect(status().isOk()).andExpect(jsonPath("$.data.hiddenReason").value(REASON));
		postAs(guide, own + "/publish", null).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("EXPERIENCE_HIDDEN"));
		postAs(guide, own + "/unpublish", null).andExpect(status().isOk());
		postAs(guide, own + "/publish", null).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("EXPERIENCE_HIDDEN"));

		unhide(admin, experienceId).andExpect(status().isOk());
		getAs(guide, "/api/account/notifications")
			.andExpect(jsonPath("$.data[0].kind").value("PROVIDER_LISTING_SHOWN"));
		postAs(guide, own + "/publish", null).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.onMarketplace").value(true));
		getAs(user(Role.SUPER_ADMIN), "/api/admin/audit?targetId=" + experienceId)
			.andExpect(jsonPath("$.data[0].route").value("/api/admin/experiences/{id}/unhide"))
			.andExpect(jsonPath("$.data[1].details.experience.reason").value(REASON));
	}

	@Test
	void aHiddenExperienceCanBeDeleted() throws Exception {
		hide(admin, experienceId, REASON).andExpect(status().isOk());
		deleteAs(guide, "/api/guide/experiences/" + experienceId).andExpect(status().isOk());
		getAs(admin, "/api/admin/experiences/" + experienceId).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.hiddenReason").value(REASON))
			.andExpect(jsonPath("$.data.deletedAt").exists());
	}

	@Test
	void anEditSavedAtTheSameMomentNeverUndoesTheHide() throws Exception {
		List<ResultActions> answers = SimultaneousSaves.run(context, Experience.class,
				List.of(() -> hide(admin, experienceId, REASON),
						() -> putAs(guide, "/api/guide/experiences/" + experienceId, FORM)));
		List<Integer> codes = answers.stream().map(a -> a.andReturn().getResponse().getStatus()).toList();
		assertThat(codes).containsExactlyInAnyOrder(200, 409);
		if (codes.getFirst() == 409) {
			hide(admin, experienceId, REASON).andExpect(status().isOk());
		}
		getAs(null, "/api/public/experiences/" + experienceId).andExpect(status().isNotFound());
	}
}
