package ma.marocsphere.modules.departures;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.text.NameKey;
import ma.marocsphere.modules.artisans.models.Artisan;
import ma.marocsphere.modules.bookings.BookingApiTest;
import ma.marocsphere.modules.cooperatives.models.Cooperative;
import ma.marocsphere.modules.departures.jobs.DepartureJobs;
import ma.marocsphere.modules.departures.models.Departure;
import ma.marocsphere.modules.departures.models.DepartureSeat;
import ma.marocsphere.modules.guides.models.Guide;
import ma.marocsphere.modules.users.models.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.test.web.servlet.ResultActions;

/** The departures of a guide or a cooperative: open, join, confirm, cancel (D-213). */
class DepartureTests extends BookingApiTest {

	static final String PUBLIC = "/api/public/departures";

	static final String CLIENT = "/api/client/departures";

	static final String GUIDE = "/api/guide/departures";

	static final String STAFF = "/api/admin/departures";

	@Autowired
	DepartureJobs jobs;

	User amina;

	User omar;

	User support;

	User admin;

	@BeforeEach
	void people() {
		amina = named(client(), "Amina", "Bennani");
		omar = named(client(), "Omar", "Kadiri");
		named(guide, "Hassan", "Idrissi");
		support = user(Role.SUPPORT);
		admin = user(Role.ADMIN);
	}

	User named(User u, String first, String last) {
		u.setFirstName(first);
		u.setLastName(last);
		return users.save(u);
	}

	/** Two days, 20 days from {@link #day}, to decide 10 days before. */
	String body(int min, int max, long price) {
		return """
				{"title":"Les ateliers de la médina","description":"À petits pas","city":"Marrakech","meetingPoint":"Café de France",
				 "startDate":"%s","startTime":"09:00","endDate":"%s","decideBy":"%s","minPeople":%d,"maxPeople":%d,
				 "pricePerPerson":%d,"included":["Le guide"],"programme":[{"day":2,"title":"Poterie"},{"day":1,"title":"Médina","details":"À pied"}],
				 "languages":["fr"]}"""
			.formatted(day.plusDays(20), day.plusDays(21), day.plusDays(10), min, max, price);
	}

	String open(int min, int max) throws Exception {
		return open(body(min, max, 60_000));
	}

	/** Staff read a guide's first one. */
	String open(String body) throws Exception {
		String id = read(postAs(guide, GUIDE, body).andExpect(status().isCreated()), "$.data.id");
		postAs(support, STAFF + "/" + id + "/approve", null).andExpect(status().isOk());
		return id;
	}

	ResultActions join(User as, String id, int people) throws Exception {
		return postAs(as, CLIENT + "/" + id + "/seat", "{\"people\":" + people + ",\"note\":\"Hello\",\"adult\":true}");
	}

	List<String> ids(User as, String path) throws Exception {
		return read(getAs(as, path).andExpect(status().isOk()), "$.data[*].id");
	}

	List<String> notified(User as, String kind) throws Exception {
		return read(getAs(as, "/api/account/notifications").andExpect(status().isOk()),
				"$.data[?(@.kind == '" + kind + "')].id");
	}

	long mails(User to, String template) {
		return mongo.getCollection(Collections.MAIL_OUTBOX)
			.countDocuments(new org.bson.Document("recipient", to.getEmail()).append("template", template));
	}

	/** The same departure, that many days later. */
	String later(String body, int days) {
		return body.replace(day.plusDays(10).toString(), "DECIDE")
			.replace(day.plusDays(21).toString(), day.plusDays(21 + days).toString())
			.replace(day.plusDays(20).toString(), day.plusDays(20 + days).toString())
			.replace("DECIDE", day.plusDays(10).toString());
	}

	// ── The host ─────────────────────────────────────────────────────────────

	@Test
	void staffReadAGuidesFirstDeparture() throws Exception {
		String id = read(postAs(guide, GUIDE, body(3, 6, 60_000)).andExpect(jsonPath("$.data.status").value("PROPOSED")),
				"$.data.id");
		assertThat(ids(null, PUBLIC)).isEmpty();
		join(client, id, 1).andExpect(status().isNotFound());
		putAs(guide, GUIDE + "/" + id, body(2, 6, 60_000)).andExpect(jsonPath("$.data.status").value("PROPOSED"));
		getAs(support, STAFF + "/summary").andExpect(jsonPath("$.data.proposed").value(1));
		postAs(user(Role.ADMIN_DATA), STAFF + "/" + id + "/approve", null).andExpect(status().isForbidden());
		postAs(support, STAFF + "/" + id + "/approve", null).andExpect(jsonPath("$.data.onSite").value(true));
		assertThat(notified(guide, "PROVIDER_DEPARTURE_APPROVED")).hasSize(1);
		assertThat(ids(null, PUBLIC)).containsExactly(id);
		postAs(guide, GUIDE, later(body(3, 6, 60_000), 5)).andExpect(jsonPath("$.data.status").value("OPEN"));
	}

	@Test
	void oneThatStaffNeverAnsweredIsCancelled() throws Exception {
		String id = read(postAs(guide, GUIDE, body(3, 6, 60_000)), "$.data.id");
		mongo.updateMulti(new Query(), Update.update("decideBy", day.minusDays(5)), Departure.class);
		postAs(support, STAFF + "/" + id + "/approve", null).andExpect(status().isConflict());
		jobs.cancelTheUndecided();
		getAs(guide, GUIDE + "/" + id).andExpect(jsonPath("$.data.cancelCause").value("NOT_APPROVED"));
		assertThat(notified(guide, "PROVIDER_DEPARTURE_CANCELLED")).hasSize(1);
	}

	@Test
	void aGuideIsNeverInTwoPlaces() throws Exception {
		String id = open(3, 6);
		String first = day.plusDays(20).toString();
		String slots = "/api/public/offerings/EXPERIENCE/" + experienceId + "/slots?from=" + first + "&to=" + first;
		List<Integer> seats = read(getAs(null, slots).andExpect(status().isOk()), "$.data.slots[*].seatsLeft");
		assertThat(seats).as("the experience is closed that day").containsOnly(0);
		String nine = day.plusDays(20).atTime(9, 0).atZone(ma.marocsphere.modules.bookings.services.SlotCalculator.ZONE)
			.toInstant()
			.toString();
		book(client, "EXPERIENCE", experienceId, nine, 1, null).andExpect(status().isConflict());
		postAs(guide, GUIDE, later(body(3, 6, 60_000), 1)).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("PROVIDER_BUSY"));
		assertThat(ids(guide, GUIDE)).as("nothing was written").containsExactly(id);
		putAs(guide, GUIDE + "/" + id, body(2, 6, 60_000)).andExpect(status().isOk());

		postAs(guide, GUIDE + "/" + id + "/cancel", "{\"reason\":\"Malade\"}").andExpect(status().isOk());
		book(client, "EXPERIENCE", experienceId, nine, 1, null).andExpect(status().isCreated());
		postAs(guide, GUIDE, body(3, 6, 60_000)).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("PROVIDER_BUSY"));
	}

	@Test
	void aGuideOpensADepartureThatEverybodyFinds() throws Exception {
		String id = open(3, 6);
		getAs(null, PUBLIC + "/" + id).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.host.type").value("GUIDE"))
			.andExpect(jsonPath("$.data.host.id").value(guideId))
			.andExpect(jsonPath("$.data.host.name").value("Hassan Idrissi"))
			.andExpect(jsonPath("$.data.programme[0].title").value("Médina"))
			.andExpect(jsonPath("$.data.pricePerPerson").value(60_000))
			.andExpect(jsonPath("$.data.joinable").value(true))
			.andExpect(jsonPath("$.data.mine").doesNotExist());
		assertThat(ids(null, PUBLIC)).containsExactly(id);
		assertThat(ids(null, PUBLIC + "?city=marrakech&language=fr&guideId=" + guideId)).containsExactly(id);
		assertThat(ids(null, PUBLIC + "?city=Safi")).isEmpty();
		assertThat(ids(null, PUBLIC + "?from=" + day.plusDays(21) + "&to=" + day.plusDays(30))).containsExactly(id);
		assertThat(ids(null, PUBLIC + "?from=" + day.plusDays(22))).isEmpty();
		getAs(null, PUBLIC + "?guideId=nothing").andExpect(status().isNotFound());
		assertThat(ids(guide, GUIDE)).containsExactly(id);
	}

	@Test
	void onlyACertifiedGuideOnTheSiteOpensOne() throws Exception {
		String id = open(3, 6);
		postAs(client, GUIDE, body(3, 6, 60_000)).andExpect(status().isForbidden());
		postAs(artisan, GUIDE, body(3, 6, 60_000)).andExpect(status().isForbidden());
		Guide g = guides.findById(guideId).orElseThrow();
		g.setAvailable(false);
		guides.save(g);
		postAs(guide, GUIDE, body(3, 6, 60_000)).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("DEPARTURE_HOST_NOT_LISTED"));
		assertThat(ids(null, PUBLIC)).as("theirs leave the site with them").isEmpty();
		getAs(null, PUBLIC + "/" + id).andExpect(status().isNotFound());
		getAs(guide, GUIDE + "/" + id).andExpect(status().isOk());
	}

	@Test
	void theRulesOfADeparture() throws Exception {
		String good = body(3, 6, 60_000);
		for (String bad : List.of(body(4, 3, 60_000), body(3, 31, 60_000), body(3, 6, 0),
				good.replace("\"decideBy\":\"" + day.plusDays(10), "\"decideBy\":\"" + day.plusDays(19)),
				good.replace("\"decideBy\":\"" + day.plusDays(10), "\"decideBy\":\"" + day.minusDays(4)),
				good.replace("\"endDate\":\"" + day.plusDays(21), "\"endDate\":\"" + day.plusDays(19)),
				good.replace("\"endDate\":\"" + day.plusDays(21), "\"endDate\":\"" + day.plusDays(23)),
				good.replace("\"day\":2", "\"day\":3"), good.replace("09:00", "9h"),
				good.replace("[\"Le guide\"]", "[]"))) {
			postAs(guide, GUIDE, bad).andExpect(status().isBadRequest());
		}
	}

	@Test
	void whatPeopleJoinedForDoesNotChange() throws Exception {
		String id = open(3, 6);
		putAs(guide, GUIDE + "/" + id, body(2, 6, 70_000)).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.pricePerPerson").value(70_000));
		join(client, id, 1).andExpect(status().isOk());
		putAs(guide, GUIDE + "/" + id, body(2, 6, 80_000)).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("DEPARTURE_LOCKED"));
		putAs(guide, GUIDE + "/" + id, body(2, 8, 70_000).replace("À petits pas", "Sans se presser"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.description").value("Sans se presser"))
			.andExpect(jsonPath("$.data.maxPeople").value(8));
		User another = user(Role.GUIDE);
		putAs(another, GUIDE + "/" + id, body(2, 6, 70_000)).andExpect(status().isNotFound());
		getAs(another, GUIDE + "/" + id + "/seats").andExpect(status().isNotFound());
	}

	// ── Join ─────────────────────────────────────────────────────────────────

	@Test
	void itIsConfirmedWhenEnoughPeopleAreIn() throws Exception {
		String id = open(3, 6);
		join(client, id, 2).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.status").value("OPEN"))
			.andExpect(jsonPath("$.data.peopleCount").value(2))
			.andExpect(jsonPath("$.data.mine.people").value(2));
		join(client, id, 4).andExpect(jsonPath("$.data.peopleCount").value(2));
		assertThat(notified(guide, "PROVIDER_DEPARTURE_JOINED")).hasSize(1);
		join(amina, id, 1).andExpect(jsonPath("$.data.status").value("CONFIRMED"));
		assertThat(notified(client, "CLIENT_DEPARTURE_CONFIRMED")).hasSize(1);
		assertThat(notified(amina, "CLIENT_DEPARTURE_CONFIRMED")).hasSize(1);
		assertThat(notified(guide, "PROVIDER_DEPARTURE_CONFIRMED")).hasSize(1);
		assertThat(mails(client, "DEPARTURE_CONFIRMED")).isEqualTo(1);

		getAs(guide, GUIDE + "/" + id + "/seats").andExpect(jsonPath("$.data.length()").value(2))
			.andExpect(jsonPath("$.data[1].name").value("Amina Bennani"))
			.andExpect(jsonPath("$.data[1].note").value("Hello"));
		String seen = getAs(omar, CLIENT + "/" + id).andExpect(jsonPath("$.data.peopleCount").value(3))
			.andReturn()
			.getResponse()
			.getContentAsString();
		assertThat(seen).as("a traveller does not read who comes").doesNotContain("Amina", amina.getId());
		getAs(client, GUIDE + "/" + id + "/seats").andExpect(status().isForbidden());

		deleteAs(amina, CLIENT + "/" + id + "/seat").andExpect(status().isOk());
		assertThat(notified(guide, "PROVIDER_DEPARTURE_LEFT")).hasSize(1);
		getAs(client, CLIENT + "/" + id).andExpect(jsonPath("$.data.status").value("CONFIRMED"))
			.andExpect(jsonPath("$.data.peopleCount").value(2));
		join(amina, id, 2).andExpect(jsonPath("$.data.peopleCount").value(4));
		assertThat(ids(amina, CLIENT)).containsExactly(id);
	}

	@Test
	void itNeverHoldsMorePeopleThanItCan() throws Exception {
		String id = open(1, 3);
		List<User> all = new ArrayList<>(List.of(client, amina, omar));
		for (int i = 0; i < 4; i++) {
			all.add(client());
		}
		try (ExecutorService pool = Executors.newFixedThreadPool(all.size())) {
			List<Callable<Integer>> asks = all.stream()
				.<Callable<Integer>>map(u -> () -> join(u, id, 1).andReturn().getResponse().getStatus())
				.toList();
			List<Integer> answers = new ArrayList<>();
			for (Future<Integer> f : pool.invokeAll(asks)) {
				answers.add(f.get());
			}
			assertThat(answers).containsOnly(200, 409);
			assertThat(answers.stream().filter(s -> s == 200).count()).isEqualTo(3);
		}
		assertThat(mongo.findById(id, Departure.class).getPeopleCount()).isEqualTo(3);
		assertThat(mongo.count(Query.query(Criteria.where("departureId").is(id)), DepartureSeat.class)).isEqualTo(3);
		getAs(null, PUBLIC + "/" + id).andExpect(jsonPath("$.data.joinable").value(false));
	}

	@Test
	void joiningNeedsAnAdultAndRoom() throws Exception {
		String id = open(2, 3);
		postAs(client, CLIENT + "/" + id + "/seat", "{\"people\":1,\"adult\":false}").andExpect(status().isBadRequest());
		postAs(client, CLIENT + "/" + id + "/seat", "{\"people\":9,\"adult\":true}").andExpect(status().isBadRequest());
		postAs(guide, CLIENT + "/" + id + "/seat", "{\"people\":1,\"adult\":true}").andExpect(status().isForbidden());
		join(client, id, 4).andExpect(status().isBadRequest());
		join(amina, id, 2).andExpect(status().isOk());
		join(client, id, 2).andExpect(status().isConflict()).andExpect(jsonPath("$.error.code").value("DEPARTURE_FULL"));
		join(client, "0".repeat(24), 1).andExpect(status().isNotFound());
		assertThat(mongo.findById(id, Departure.class).getPeopleCount()).isEqualTo(2);
	}

	// ── The day to decide ────────────────────────────────────────────────────

	@Test
	void itIsCancelledWhenTooFewPeopleJoinedInTime() throws Exception {
		String id = open(3, 6);
		String confirmed = open(later(body(1, 6, 60_000), 5));
		join(client, id, 1).andExpect(status().isOk());
		join(client, confirmed, 1).andExpect(status().isOk());
		jobs.cancelTheUndecided();
		getAs(client, CLIENT + "/" + id).andExpect(jsonPath("$.data.status").value("OPEN"));

		mongo.updateMulti(new Query(), Update.update("decideBy", day.minusDays(5)), Departure.class);
		join(amina, id, 1).andExpect(status().isNotFound());
		assertThat(ids(null, PUBLIC)).containsExactly(confirmed);
		jobs.cancelTheUndecided();
		jobs.cancelTheUndecided();
		getAs(client, CLIENT + "/" + id).andExpect(jsonPath("$.data.status").value("CANCELLED"))
			.andExpect(jsonPath("$.data.cancelCause").value("MINIMUM_NOT_REACHED"));
		getAs(client, CLIENT + "/" + confirmed).andExpect(jsonPath("$.data.status").value("CONFIRMED"));
		assertThat(notified(client, "CLIENT_DEPARTURE_CANCELLED")).hasSize(1);
		assertThat(notified(guide, "PROVIDER_DEPARTURE_CANCELLED")).hasSize(1);
		assertThat(mails(client, "DEPARTURE_CANCELLED")).isEqualTo(1);
	}

	@Test
	void theGuideLeavesWithFewerOrCancels() throws Exception {
		String id = open(4, 6);
		postAs(guide, GUIDE + "/" + id + "/confirm", null).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("DEPARTURE_EMPTY"));
		join(client, id, 1).andExpect(status().isOk());
		postAs(guide, GUIDE + "/" + id + "/confirm", null).andExpect(jsonPath("$.data.status").value("CONFIRMED"));
		assertThat(notified(client, "CLIENT_DEPARTURE_CONFIRMED")).hasSize(1);
		assertThat(notified(guide, "PROVIDER_DEPARTURE_CONFIRMED")).as("they did it").isEmpty();

		postAs(guide, GUIDE + "/" + id + "/cancel", "{\"reason\":\" \"}").andExpect(status().isBadRequest());
		postAs(guide, GUIDE + "/" + id + "/cancel", "{\"reason\":\"Je suis malade\"}")
			.andExpect(jsonPath("$.data.status").value("CANCELLED"));
		getAs(client, CLIENT + "/" + id).andExpect(jsonPath("$.data.cancelReason").value("Je suis malade"));
		assertThat(ids(null, PUBLIC)).isEmpty();
		deleteAs(client, CLIENT + "/" + id + "/seat").andExpect(status().isConflict());
		putAs(guide, GUIDE + "/" + id, body(4, 6, 60_000)).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("DEPARTURE_CLOSED"));
	}

	// ── Staff ────────────────────────────────────────────────────────────────

	String cooperative(boolean published) {
		String name = "Coopérative " + System.nanoTime();
		Cooperative c = new Cooperative(name, NameKey.of(name), "Safi", null);
		String id = mongo.save(c).getId();
		if (published) {
			mongo.updateFirst(Query.query(Criteria.where("_id").is(id)), Update.update("publishedAt", Instant.now()),
					Cooperative.class);
		}
		return id;
	}

	String forCooperative(String cooperativeId) {
		String artisanId = artisans.findByUserId(artisan.getId()).orElseThrow().getId();
		return "{\"cooperativeId\":\"" + cooperativeId + "\",\"artisanId\":\"" + artisanId + "\",\"departure\":" + body(2, 6, 35_000) + "}";
	}

	@Test
	void staffKeepTheDeparturesOfACooperative() throws Exception {
		String cooperative = cooperative(true);
		postAs(admin, STAFF, forCooperative(cooperative(false))).andExpect(status().isNotFound());
		postAs(user(Role.ADMIN_DATA), STAFF, forCooperative(cooperative)).andExpect(status().isForbidden());
		postAs(admin, STAFF, forCooperative(cooperative)).andExpect(status().isBadRequest());
		named(artisan, "Fatima", "Alami");
		mongo.updateFirst(Query.query(Criteria.where("userId").is(artisan.getId())),
				Update.update("cooperativeId", new org.bson.types.ObjectId(cooperative)), Artisan.class);
		String id = read(postAs(admin, STAFF, forCooperative(cooperative)).andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.departure.artisan.name").value("Fatima Alami"))
			.andExpect(jsonPath("$.data.onSite").value(true))
			.andExpect(jsonPath("$.data.departure.host.type").value("COOPERATIVE")), "$.data.departure.id");
		assertThat(ids(null, PUBLIC + "?cooperativeId=" + cooperative)).containsExactly(id);
		join(client, id, 1).andExpect(status().isOk());
		getAs(artisan, "/api/artisan/departures").andExpect(status().isOk()).andExpect(jsonPath("$.data[0].id").value(id))
			.andExpect(jsonPath("$.data[0].peopleCount").value(1));
		getAs(guide, "/api/artisan/departures").andExpect(status().isForbidden());
		postAs(admin, "/api/admin/network/partners", "{\"kind\":\"COOPERATIVE\",\"partner\":{\"name\":\"X\",\"city\":\"Safi\"}}")
			.andExpect(status().isBadRequest());
		String partner = read(postAs(admin, "/api/admin/network/partners", "{\"kind\":\"COOPERATIVE\",\"cooperativeId\":\"" + cooperative
				+ "\",\"partner\":{\"name\":\"X\",\"city\":\"Safi\"}}").andExpect(status().isCreated()), "$.data.id");
		String key = read(postAs(admin, "/api/admin/network/partners/" + partner + "/key", null), "$.data.key");
		call(get("/api/public/network/departures").header("X-Partner-Key", key), (User) null).andExpect(status().isOk())
			.andExpect(jsonPath("$.data[0].departure.id").value(id))
			.andExpect(jsonPath("$.data[0].travellers[0].name").value(client.getFirstName()));
		deleteAs(admin, "/api/admin/cooperatives/" + cooperative).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("COOPERATIVE_IN_USE"));
		postAs(admin, STAFF + "/" + id + "/confirm", null).andExpect(jsonPath("$.data.departure.status").value("CONFIRMED"));

		String into = cooperative(true);
		postAs(admin, "/api/admin/cooperatives/" + cooperative + "/merge", "{\"intoId\":\"" + into + "\"}")
			.andExpect(status().isOk());
		getAs(null, PUBLIC + "/" + id).andExpect(jsonPath("$.data.host.id").value(into));
	}

	@Test
	void staffCancelAGuidesDepartureButDoNotWriteIt() throws Exception {
		String id = open(3, 6);
		join(client, id, 1).andExpect(status().isOk());
		join(amina, id, 1).andExpect(status().isOk());
		getAs(support, STAFF + "/summary").andExpect(jsonPath("$.data.open").value(1))
			.andExpect(jsonPath("$.data.travellers").value(2));
		getAs(client, STAFF).andExpect(status().isForbidden());
		putAs(admin, STAFF + "/" + id, body(3, 6, 1_000)).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("DEPARTURE_GUIDE_ONLY"));

		List<String> hers = read(getAs(support, STAFF + "/" + id + "/seats"),
				"$.data[?(@.email == '" + amina.getEmail() + "')].seat.id");
		deleteAs(support, STAFF + "/" + id + "/seats/" + hers.getFirst()).andExpect(status().isOk());
		assertThat(notified(amina, "CLIENT_DEPARTURE_REMOVED")).hasSize(1);
		join(amina, id, 1).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("DEPARTURE_JOIN_REFUSED"));

		postAs(support, STAFF + "/" + id + "/cancel", "{\"reason\":\"Doublon\"}")
			.andExpect(jsonPath("$.data.departure.cancelCause").value("STAFF"))
			.andExpect(jsonPath("$.data.onSite").value(false));
		assertThat(notified(guide, "PROVIDER_DEPARTURE_CANCELLED")).hasSize(1);
		assertThat(notified(client, "CLIENT_DEPARTURE_CANCELLED")).hasSize(1);
		assertThat(notified(amina, "CLIENT_DEPARTURE_CANCELLED")).isEmpty();
	}

	// ── Who waits, and who still comes (D-214) ───────────────────────────────

	ResultActions waitFor(User as, String id, int people) throws Exception {
		return postAs(as, CLIENT + "/" + id + "/seat", "{\"people\":" + people + ",\"adult\":true,\"waitlist\":true}");
	}

	@Test
	void whoWaitsGetsThePlacesGivenBack() throws Exception {
		String id = open(2, 4);
		join(client, id, 4).andExpect(status().isOk());
		join(amina, id, 1).andExpect(jsonPath("$.error.code").value("DEPARTURE_FULL"));
		waitFor(amina, id, 5).andExpect(status().isBadRequest());
		waitFor(amina, id, 3).andExpect(status().isOk()).andExpect(jsonPath("$.data.mine.status").value("WAITING"))
			.andExpect(jsonPath("$.data.peopleCount").value(4)).andExpect(jsonPath("$.data.waitable").value(true));
		waitFor(omar, id, 2).andExpect(status().isOk());
		assertThat(ids(omar, CLIENT)).containsExactly(id);
		List<String> hostReads = read(getAs(guide, GUIDE + "/" + id + "/seats"), "$.data[*].status");
		assertThat(hostReads).containsExactly("JOINED", "WAITING", "WAITING");

		deleteAs(client, CLIENT + "/" + id + "/seat").andExpect(status().isOk());
		getAs(amina, CLIENT + "/" + id).andExpect(jsonPath("$.data.mine.status").value("JOINED"))
			.andExpect(jsonPath("$.data.peopleCount").value(3));
		getAs(omar, CLIENT + "/" + id).andExpect(jsonPath("$.data.mine.status").value("WAITING"));
		assertThat(notified(amina, "CLIENT_DEPARTURE_PLACE_FOUND")).hasSize(1);
		assertThat(mails(amina, "DEPARTURE_PLACE_FOUND")).isEqualTo(1);
		assertThat(notified(omar, "CLIENT_DEPARTURE_PLACE_FOUND")).isEmpty();

		putAs(guide, GUIDE + "/" + id, body(2, 6, 60_000)).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.peopleCount").value(5));
		getAs(omar, CLIENT + "/" + id).andExpect(jsonPath("$.data.mine.status").value("JOINED"));
	}

	@Test
	void whoOnlyWaitsLeavesWithoutFreeingAPlace() throws Exception {
		String id = open(2, 2);
		join(client, id, 2).andExpect(status().isOk());
		waitFor(amina, id, 1).andExpect(status().isOk());
		waitFor(omar, id, 1).andExpect(status().isOk());
		deleteAs(amina, CLIENT + "/" + id + "/seat").andExpect(status().isOk());
		getAs(null, PUBLIC + "/" + id).andExpect(jsonPath("$.data.peopleCount").value(2));
		assertThat(notified(guide, "PROVIDER_DEPARTURE_LEFT")).isEmpty();
		postAs(guide, GUIDE + "/" + id + "/cancel", "{\"reason\":\"Malade\"}").andExpect(status().isOk());
		assertThat(notified(omar, "CLIENT_DEPARTURE_CANCELLED")).as("who waits is told too").hasSize(1);
		assertThat(notified(amina, "CLIENT_DEPARTURE_CANCELLED")).isEmpty();
	}

	@Test
	void theTravellersSayWhetherTheyStillCome() throws Exception {
		String id = open(2, 6);
		join(client, id, 1).andExpect(status().isOk());
		join(amina, id, 1).andExpect(jsonPath("$.data.mine.askedToConfirm").value(false));
		postAs(client, CLIENT + "/" + id + "/seat/coming", null).andExpect(status().isConflict());
		jobs.remind();
		assertThat(notified(client, "CLIENT_DEPARTURE_STILL_COMING")).as("too early").isEmpty();

		java.time.LocalDate soon = java.time.LocalDate.now(ma.marocsphere.modules.bookings.services.SlotCalculator.ZONE)
			.plusDays(3);
		mongo.updateMulti(new Query(), new Update().set("startDate", soon).set("endDate", soon)
			.set("decideBy", soon.minusDays(3)), Departure.class);
		jobs.remind();
		jobs.remind();
		assertThat(notified(client, "CLIENT_DEPARTURE_STILL_COMING")).as("once").hasSize(1);
		assertThat(mails(amina, "DEPARTURE_STILL_COMING")).isEqualTo(1);
		postAs(client, CLIENT + "/" + id + "/seat/coming", null).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.mine.askedToConfirm").value(false));
		getAs(amina, CLIENT + "/" + id).andExpect(jsonPath("$.data.mine.askedToConfirm").value(true));
		join(omar, id, 1).andExpect(jsonPath("$.data.mine.askedToConfirm").value(false));
		List<Object> answers = read(getAs(guide, GUIDE + "/" + id + "/seats"), "$.data[?(@.comingAt != null)].name");
		assertThat(answers).hasSize(2);
	}

	@Test
	void anOutingIsCancelledTwoDaysBeforeAndALongerOneAWeek() throws Exception {
		String longer = body(2, 6, 60_000);
		String oneDay = longer.replace(day.plusDays(21).toString(), day.plusDays(20).toString()).replace("\"day\":2", "\"day\":1");
		String decide = day.plusDays(10).toString();
		postAs(guide, GUIDE, longer.replace(decide, day.plusDays(13).toString())).andExpect(status().isBadRequest());
		postAs(guide, GUIDE, oneDay.replace(decide, day.plusDays(18).toString())).andExpect(status().isBadRequest());
		postAs(guide, GUIDE, oneDay.replace(decide, day.plusDays(17).toString())).andExpect(status().isCreated());
	}

	@Test
	void whatTheyWroteIsErasedNinetyDaysAfter() throws Exception {
		String id = open(2, 6);
		join(client, id, 1).andExpect(status().isOk());
		jobs.decide();
		assertThat(mongo.findOne(new Query(), DepartureSeat.class).getNote()).isEqualTo("Hello");
		mongo.updateMulti(new Query(), Update.update("endDate", day.minusDays(120)), Departure.class);
		jobs.decide();
		assertThat(mongo.findOne(new Query(), DepartureSeat.class).getNote()).isNull();
	}

	// ── The end of an account ────────────────────────────────────────────────

	@Test
	void aClosedAccountGivesItsPlacesBack() throws Exception {
		String id = open(3, 6);
		join(client, id, 2).andExpect(status().isOk());
		String clientId = clients.findByUserId(client.getId()).orElseThrow().getId();
		deleteAs(admin, "/api/admin/clients/" + clientId).andExpect(status().isOk());
		assertThat(mongo.findById(id, Departure.class).getPeopleCount()).isZero();
		assertThat(mongo.count(new Query(), DepartureSeat.class)).isZero();
	}

	@Test
	void aGuideWhoClosesTheirAccountCancelsTheirDepartures() throws Exception {
		String id = open(3, 6);
		join(client, id, 2).andExpect(status().isOk());
		deleteAs(admin, "/api/admin/guides/" + guideId).andExpect(status().isOk());
		getAs(client, CLIENT + "/" + id).andExpect(jsonPath("$.data.status").value("CANCELLED"))
			.andExpect(jsonPath("$.data.cancelCause").value("HOST_LEFT"));
		assertThat(notified(client, "CLIENT_DEPARTURE_CANCELLED")).hasSize(1);
	}
}
