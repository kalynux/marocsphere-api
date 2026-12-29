package ma.marocsphere.modules.itineraries;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.common.VisitPoint;
import ma.marocsphere.core.database.Collections;
import ma.marocsphere.modules.bookings.BookingApiTest;
import ma.marocsphere.modules.itineraries.models.Itinerary;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.support.SimultaneousSaves;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.test.web.servlet.ResultActions;

/** A client's itineraries: building, editing, stops that outlive their target (3.8, D-16, D-60). */
class ItineraryApiTests extends BookingApiTest {

	@Autowired
	ConfigurableApplicationContext context;

	User admin;

	String jemaa;

	@BeforeEach
	void aLandmark() throws Exception {
		admin = user(Role.ADMIN);
		jemaa = landmark("Jemaa el-Fna");
	}

	String landmark(String name) throws Exception {
		return read(postAs(admin, "/api/admin/landmarks", """
				{"name":"%s","category":"SQUARE","zone":"Marrakech","latitude":31.6258,"longitude":-7.9891}"""
			.formatted(name)).andExpect(status().isCreated()), "$.data.id");
	}

	String artisanId() {
		return artisans.findByUserId(artisan.getId()).orElseThrow().getId();
	}

	static String trip(String stopsDay1, String stopsDay2) {
		return """
				{"title":"Marrakech et Safi","startDate":"2027-03-01","notes":"Premier voyage",
				 "days":[{"city":"Marrakech","note":"Arrivée","stops":[%s]},{"city":"Safi","stops":[%s]}]}"""
			.formatted(stopsDay1, stopsDay2);
	}

	static String stop(String kind, String refId) {
		return "{\"kind\":\"%s\",\"refId\":\"%s\"}".formatted(kind, refId);
	}

	static String note(String title) {
		return "{\"kind\":\"NOTE\",\"title\":\"%s\",\"time\":\"20:00\"}".formatted(title);
	}

	String fullTrip() {
		return trip(stop("LANDMARK", jemaa).replace("}", ",\"time\":\"10:00\"}") + "," + stop("EXPERIENCE", experienceId)
				+ "," + note("Dîner sur la place"), stop("ARTISAN", artisanId()) + "," + stop("GUIDE", guideId));
	}

	@Test
	void aClientBuildsAnItineraryWithEveryKindOfStop() throws Exception {
		String id = read(postAs(client, "/api/client/itineraries", fullTrip())
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.title").value("Marrakech et Safi"))
			.andExpect(jsonPath("$.data.generatedByAi").value(false))
			.andExpect(jsonPath("$.data.endDate").value("2027-03-02"))
			.andExpect(jsonPath("$.data.days[0].number").value(1))
			.andExpect(jsonPath("$.data.days[0].date").value("2027-03-01"))
			.andExpect(jsonPath("$.data.days[1].date").value("2027-03-02"))
			.andExpect(jsonPath("$.data.days[0].stops[0].title").value("Jemaa el-Fna"))
			.andExpect(jsonPath("$.data.days[0].stops[0].time").value("10:00"))
			.andExpect(jsonPath("$.data.days[0].stops[0].latitude").value(31.6258))
			.andExpect(jsonPath("$.data.days[0].stops[1].title").value("Médina walk"))
			.andExpect(jsonPath("$.data.days[0].stops[2].kind").value("NOTE"))
			.andExpect(jsonPath("$.data.days[0].stops[2].available").value(true))
			.andExpect(jsonPath("$.data.days[1].stops[0].title")
				.value((artisan.getFirstName() + " " + artisan.getLastName()).strip()))
			.andExpect(jsonPath("$.data.days[1].stops[1].refId").value(guideId)), "$.data.id");

		getAs(client, "/api/client/itineraries")
			.andExpect(jsonPath("$.meta.total").value(1))
			.andExpect(jsonPath("$.data[0].id").value(id))
			.andExpect(jsonPath("$.data[0].dayCount").value(2))
			.andExpect(jsonPath("$.data[0].stopCount").value(5))
			.andExpect(jsonPath("$.data[0].cities", contains("Marrakech", "Safi")));

		// Editing: one day left, no start date.
		putAs(client, "/api/client/itineraries/" + id, """
				{"title":"Juste Marrakech","days":[{"city":"Marrakech","stops":[%s]}]}""".formatted(note("Hammam")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.days", hasSize(1)))
			.andExpect(jsonPath("$.data.startDate").doesNotExist())
			.andExpect(jsonPath("$.data.days[0].date").doesNotExist())
			.andExpect(jsonPath("$.data.notes").doesNotExist());
	}

	@Test
	void eachStopIsChecked() throws Exception {
		String path = "/api/client/itineraries";
		postAs(client, path, trip("{\"kind\":\"NOTE\"}", ""))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields['days[0].stops[0].title']").exists());
		postAs(client, path, trip("", "{\"kind\":\"LANDMARK\"}"))
			.andExpect(jsonPath("$.error.details.fields['days[1].stops[0].refId']").exists());
		postAs(client, path, trip(stop("LANDMARK", experienceId), ""))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields['days[0].stops[0].refId']").value("No landmark has this id"));
		postAs(client, path, trip("{\"kind\":\"NOTE\",\"title\":\"x\",\"refId\":\"" + jemaa + "\"}", ""))
			.andExpect(status().isBadRequest());
		postAs(client, path, trip("{\"kind\":\"NOTE\",\"title\":\"x\",\"time\":\"25:00\"}", ""))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields['days[0].stops[0].time']").exists());
		postAs(client, path, "{\"days\":[]}")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.title").exists());

		// A guide who is not listed any more cannot be added.
		var g = guides.findById(guideId).orElseThrow();
		g.setAvailable(false);
		guides.save(g);
		postAs(client, path, trip(stop("GUIDE", guideId), ""))
			.andExpect(jsonPath("$.error.details.fields['days[0].stops[0].refId']")
				.value("Nothing on the marketplace has this id"));
		assertThat(mongo.getCollection(Collections.ITINERARIES).countDocuments()).isZero();
	}

	@Test
	void aSavedStopOutlivesItsTargetAndShowsItsCurrentName() throws Exception {
		String koutoubia = landmark("Koutoubia");
		String body = trip(stop("LANDMARK", jemaa) + "," + stop("LANDMARK", koutoubia), "");
		String id = read(postAs(client, "/api/client/itineraries", body).andExpect(status().isCreated()), "$.data.id");

		putAs(admin, "/api/admin/landmarks/" + koutoubia, """
				{"name":"Mosquée Koutoubia","category":"MOSQUE","zone":"Marrakech","latitude":31.6237,"longitude":-7.9937}""")
			.andExpect(status().isOk());
		deleteAs(admin, "/api/admin/landmarks/" + jemaa).andExpect(status().isOk());

		getAs(client, "/api/client/itineraries/" + id)
			.andExpect(jsonPath("$.data.days[0].stops[0].title").value("Jemaa el-Fna"))
			.andExpect(jsonPath("$.data.days[0].stops[0].available").value(false))
			.andExpect(jsonPath("$.data.days[0].stops[0].latitude").doesNotExist())
			.andExpect(jsonPath("$.data.days[0].stops[1].title").value("Mosquée Koutoubia"))
			.andExpect(jsonPath("$.data.days[0].stops[1].available").value(true));

		// Saving again keeps the stop whose landmark is gone; a new one pointing at it is refused.
		putAs(client, "/api/client/itineraries/" + id, body)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.days[0].stops[0].title").value("Jemaa el-Fna"));
		putAs(client, "/api/client/itineraries/" + id, trip(stop("LANDMARK", jemaa), stop("LANDMARK", jemaa)))
			.andExpect(status().isOk());
		String gone = landmark("Bab Agnaou");
		deleteAs(admin, "/api/admin/landmarks/" + gone).andExpect(status().isOk());
		putAs(client, "/api/client/itineraries/" + id, trip(stop("LANDMARK", jemaa) + "," + stop("LANDMARK", gone), ""))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields['days[0].stops[1].refId']").exists());
	}

	@Test
	void aHiddenExperienceCannotBeAddedButAStopAlreadySavedStays() throws Exception {
		String saved = trip(stop("EXPERIENCE", experienceId), "");
		String id = read(postAs(client, "/api/client/itineraries", saved).andExpect(status().isCreated()), "$.data.id");
		postAs(admin, "/api/admin/experiences/" + experienceId + "/hide", "{\"reason\":\"Copie\"}")
			.andExpect(status().isOk());

		getAs(client, "/api/client/itineraries/" + id).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.days[0].stops[0].available").value(false));
		putAs(client, "/api/client/itineraries/" + id, saved).andExpect(status().isOk());
		postAs(client, "/api/client/itineraries", saved).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields['days[0].stops[0].refId']")
				.value("Nothing on the marketplace has this id"));
	}

	@Test
	void ofTwoSavesAtTheSameMomentOneWinsAndTheOtherIsAConflict() throws Exception {
		String path = "/api/client/itineraries/" + read(
				postAs(client, "/api/client/itineraries", "{\"title\":\"Avant\"}").andExpect(status().isCreated()),
				"$.data.id");
		List<ResultActions> answers = SimultaneousSaves.run(context, Itinerary.class,
				List.of(() -> putAs(client, path, "{\"title\":\"Un\"}"),
						() -> putAs(client, path, "{\"title\":\"Deux\"}")));

		List<Integer> statuses = answers.stream().map(a -> a.andReturn().getResponse().getStatus()).toList();
		assertThat(statuses).containsExactlyInAnyOrder(200, 409);
		answers.get(statuses.indexOf(409)).andExpect(jsonPath("$.error.code").value("CONFLICT"));
		getAs(client, path)
			.andExpect(jsonPath("$.data.title").value(statuses.indexOf(200) == 0 ? "Un" : "Deux"));
	}

	@Test
	void aSharedTripShowsThePlacesAndNothingOfThePerson() throws Exception {
		String path = "/api/client/itineraries/" + read(
				postAs(client, "/api/client/itineraries", fullTrip()).andExpect(status().isCreated()), "$.data.id");
		getAs(client, path).andExpect(jsonPath("$.data.shareToken").doesNotExist());
		var a = artisans.findByUserId(artisan.getId()).orElseThrow();
		a.setVisitPoint(new VisitPoint(32.3, -9.23, null, null, Instant.now()));
		artisans.save(a);
		var g = guides.findById(guideId).orElseThrow();
		g.setVisitPoint(new VisitPoint(31.6, -7.9, null, null, null));
		guides.save(g);

		String token = read(postAs(client, path + "/share", "{}").andExpect(status().isOk()), "$.data.shareToken");
		assertThat(token).hasSize(22);
		assertThat(read(postAs(client, path + "/share", "{}"), "$.data.shareToken")).isEqualTo(token);
		getAs(client, "/api/client/itineraries").andExpect(jsonPath("$.data[0].shareToken").value(token));

		String shared = getAs(null, "/api/public/itineraries/" + token).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.title").value("Marrakech et Safi"))
			.andExpect(jsonPath("$.data.days[0].number").value(1))
			.andExpect(jsonPath("$.data.days[0].city").value("Marrakech"))
			.andExpect(jsonPath("$.data.days[0].stops", hasSize(2)))
			.andExpect(jsonPath("$.data.days[0].stops[0].title").value("Jemaa el-Fna"))
			.andExpect(jsonPath("$.data.days[0].stops[0].latitude").value(31.6258))
			.andExpect(jsonPath("$.data.days[1].stops[0].refId").value(artisanId()))
			.andExpect(jsonPath("$.data.days[1].stops[0].latitude").value(32.3))
			.andExpect(jsonPath("$.data.days[1].stops[1].refId").value(guideId))
			.andExpect(jsonPath("$.data.days[1].stops[1].latitude").doesNotExist())
			.andReturn()
			.getResponse()
			.getContentAsString(StandardCharsets.UTF_8);
		assertThat(shared).doesNotContain("Premier voyage", "Arrivée", "Dîner", "2027-03", "10:00", client.getId(),
				client.getLastName(), path.substring(path.lastIndexOf('/') + 1));

		// An edit keeps the link, and a place that is gone leaves the shared page.
		deleteAs(admin, "/api/admin/landmarks/" + jemaa).andExpect(status().isOk());
		putAs(client, path, fullTrip().replace("Marrakech et Safi", "Notre voyage")).andExpect(status().isOk());
		getAs(null, "/api/public/itineraries/" + token).andExpect(jsonPath("$.data.title").value("Notre voyage"))
			.andExpect(jsonPath("$.data.days[0].stops", hasSize(1)));
	}

	@Test
	void onlyItsClientSharesATripAndALinkTakenBackIsDead() throws Exception {
		String path = "/api/client/itineraries/" + read(
				postAs(client, "/api/client/itineraries", fullTrip()).andExpect(status().isCreated()), "$.data.id");
		User other = client();
		postAs(other, path + "/share", "{}").andExpect(status().isNotFound());
		postAs(null, path + "/share", "{}").andExpect(status().isUnauthorized());
		getAs(null, "/api/public/itineraries/" + path.substring(path.lastIndexOf('/') + 1))
			.andExpect(status().isNotFound());

		String token = read(postAs(client, path + "/share", "{}"), "$.data.shareToken");
		deleteAs(other, path + "/share").andExpect(status().isNotFound());
		getAs(null, "/api/public/itineraries/" + token).andExpect(status().isOk());
		deleteAs(client, path + "/share").andExpect(status().isOk());
		getAs(null, "/api/public/itineraries/" + token).andExpect(status().isNotFound());
		getAs(client, path).andExpect(status().isOk());

		String again = read(postAs(client, path + "/share", "{}"), "$.data.shareToken");
		assertThat(again).isNotEqualTo(token);
		deleteAs(client, path).andExpect(status().isOk());
		getAs(null, "/api/public/itineraries/" + again).andExpect(status().isNotFound());
	}

	@Test
	void onlyItsClientSeesItAndClosingTheAccountDeletesIt() throws Exception {
		String id = read(postAs(client, "/api/client/itineraries", fullTrip()).andExpect(status().isCreated()),
				"$.data.id");
		User other = client();
		getAs(other, "/api/client/itineraries/" + id).andExpect(status().isNotFound());
		putAs(other, "/api/client/itineraries/" + id, fullTrip()).andExpect(status().isNotFound());
		deleteAs(other, "/api/client/itineraries/" + id).andExpect(status().isNotFound());
		getAs(other, "/api/client/itineraries").andExpect(jsonPath("$.meta.total").value(0));
		getAs(guide, "/api/client/itineraries").andExpect(status().isForbidden());

		String second = read(postAs(client, "/api/client/itineraries", fullTrip()), "$.data.id");
		deleteAs(client, "/api/client/itineraries/" + second).andExpect(status().isOk());
		getAs(client, "/api/client/itineraries/" + second).andExpect(status().isNotFound());

		String profile = clients.findByUserId(client.getId()).orElseThrow().getId();
		deleteAs(admin, "/api/admin/clients/" + profile).andExpect(status().isOk());
		assertThat(mongo.getCollection(Collections.ITINERARIES).countDocuments()).isZero();
	}
}
