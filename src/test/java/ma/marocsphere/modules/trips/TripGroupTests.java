package ma.marocsphere.modules.trips;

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
import ma.marocsphere.modules.bookings.BookingApiTest;
import ma.marocsphere.modules.trips.models.TripGroup;
import ma.marocsphere.modules.trips.services.TripDiscussionService;
import ma.marocsphere.modules.users.models.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

/** The travel groups: find, join, talk, choose, and what support does (D-212). */
class TripGroupTests extends BookingApiTest {

	static final String PUBLIC = "/api/public/community/trips";

	static final String TRIPS = "/api/client/community/trips";

	static final String STAFF = "/api/admin/community/trips";

	@Autowired
	TripDiscussionService discussions;

	User amina;

	User omar;

	User support;

	User admin;

	@BeforeEach
	void travellersAndStaff() {
		amina = named(client(), "Amina", "Bennani");
		omar = named(client(), "Omar", "Kadiri");
		named(client, "John", "Smith");
		support = user(Role.SUPPORT);
		admin = user(Role.ADMIN);
	}

	User named(User u, String first, String last) {
		u.setFirstName(first);
		u.setLastName(last);
		return users.save(u);
	}

	/** A trip of three days that starts in {@code inDays}. */
	String body(String city, int inDays, int places) {
		return """
				{"title":"Fès par ses artisans","description":"Sans se presser","city":"%s","startDate":"%s","endDate":"%s",
				 "places":%d,"languages":["fr","en"],"interestGroupId":null,"adult":true}"""
			.formatted(city, day.plusDays(inDays), day.plusDays(inDays + 2L), places);
	}

	String trip(User organiser, int places) throws Exception {
		return read(postAs(organiser, TRIPS, body("Fès", 10, places)).andExpect(status().isCreated()), "$.data.id");
	}

	ResultActions ask(User as, String trip) throws Exception {
		return postAs(as, TRIPS + "/" + trip + "/requests", "{\"note\":\"I love pottery\",\"adult\":true}");
	}

	/** The id that stands for this person in the group, as the organiser reads it. */
	String memberId(User organiser, String trip, String name) throws Exception {
		List<String> ids = read(getAs(organiser, TRIPS + "/" + trip + "/members").andExpect(status().isOk()),
				"$.data[?(@.name == '" + name + "')].id");
		assertThat(ids).hasSize(1);
		return ids.getFirst();
	}

	ResultActions accept(User organiser, String trip, String name) throws Exception {
		return postAs(organiser, TRIPS + "/" + trip + "/members/" + memberId(organiser, trip, name) + "/accept", null);
	}

	/** Amina's group, with John in it. */
	String shared(int places) throws Exception {
		String id = trip(amina, places);
		ask(client, id).andExpect(status().isOk());
		accept(amina, id, "John S.").andExpect(status().isOk());
		return id;
	}

	String say(User as, String trip, String text) throws Exception {
		return read(postAs(as, TRIPS + "/" + trip + "/messages", "{\"body\":\"" + text + "\"}")
			.andExpect(status().isCreated()), "$.data.id");
	}

	List<String> ids(User as, String path) throws Exception {
		return read(getAs(as, path).andExpect(status().isOk()), "$.data[*].id");
	}

	List<String> notified(User as, String kind) throws Exception {
		return read(getAs(as, "/api/account/notifications").andExpect(status().isOk()),
				"$.data[?(@.kind == '" + kind + "')].id");
	}

	String clientId(User u) {
		return clients.findByUserId(u.getId()).orElseThrow().getId();
	}

	// ── Find ─────────────────────────────────────────────────────────────────

	@Test
	void aTripIsFoundByItsCityItsDatesAndItsLanguage() throws Exception {
		String id = trip(amina, 4);
		assertThat(ids(null, PUBLIC)).containsExactly(id);
		assertThat(ids(null, PUBLIC + "?city=fes")).containsExactly(id);
		assertThat(ids(null, PUBLIC + "?city=Safi")).isEmpty();
		assertThat(ids(null, PUBLIC + "?language=en")).containsExactly(id);
		assertThat(ids(null, PUBLIC + "?language=ar")).isEmpty();
		assertThat(ids(null, PUBLIC + "?from=" + day.plusDays(12) + "&to=" + day.plusDays(20))).containsExactly(id);
		assertThat(ids(null, PUBLIC + "?from=" + day.plusDays(13))).isEmpty();
		assertThat(ids(null, PUBLIC + "?to=" + day.plusDays(9))).isEmpty();
		getAs(null, PUBLIC + "?from=" + day.plusDays(9) + "&to=" + day).andExpect(status().isBadRequest());
	}

	@Test
	void aVisitorDoesNotReadWhoTravels() throws Exception {
		String id = trip(amina, 4);
		getAs(null, PUBLIC + "/" + id).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.startDate").value(day.plusDays(10).toString()))
			.andExpect(jsonPath("$.data.organiser").doesNotExist())
			.andExpect(jsonPath("$.data.mine").doesNotExist());
		String seen = getAs(client, TRIPS + "/" + id).andExpect(jsonPath("$.data.organiser").value("Amina B."))
			.andExpect(jsonPath("$.data.organisedByMe").value(false))
			.andReturn()
			.getResponse()
			.getContentAsString();
		assertThat(seen).doesNotContain(amina.getId(), amina.getEmail(), amina.getPhone(), "Bennani");
	}

	@Test
	void theRulesOfATrip() throws Exception {
		postAs(null, TRIPS, body("Fès", 10, 4)).andExpect(status().isUnauthorized());
		postAs(guide, TRIPS, body("Fès", 10, 4)).andExpect(status().isForbidden());
		postAs(amina, TRIPS, body("Fès", 10, 1)).andExpect(status().isBadRequest());
		postAs(amina, TRIPS, body("Fès", 10, 13)).andExpect(status().isBadRequest());
		postAs(amina, TRIPS, body("Fès", -10, 4)).andExpect(status().isBadRequest());
		postAs(amina, TRIPS, body("Fès", 10, 4).replace("\"adult\":true", "\"adult\":false"))
			.andExpect(status().isBadRequest());
		omar.setEmailVerifiedAt(null);
		users.save(omar);
		postAs(omar, TRIPS, body("Fès", 10, 4)).andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("EMAIL_NOT_VERIFIED"));
		for (int i = 0; i < 5; i++) {
			trip(amina, 4);
		}
		postAs(amina, TRIPS, body("Fès", 10, 4)).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("TRIP_LIMIT_REACHED"));
	}

	// ── Join ─────────────────────────────────────────────────────────────────

	@Test
	void nobodyIsInBeforeTheOrganiserSaysYes() throws Exception {
		String id = trip(amina, 3);
		postAs(client, TRIPS + "/" + id + "/requests", "{\"adult\":false}").andExpect(status().isBadRequest());
		ask(client, id).andExpect(jsonPath("$.data.mine").value("REQUESTED"));
		ask(client, id).andExpect(status().isOk());
		assertThat(notified(amina, "TRIP_REQUEST_RECEIVED")).as("asked twice, told once").hasSize(1);
		getAs(client, TRIPS + "/" + id + "/messages").andExpect(status().isNotFound());
		getAs(client, TRIPS + "/" + id + "/members").andExpect(status().isNotFound());
		getAs(amina, TRIPS + "/" + id + "/members").andExpect(jsonPath("$.data[1].note").value("I love pottery"));

		String john = memberId(amina, id, "John S.");
		postAs(client, TRIPS + "/" + id + "/members/" + john + "/accept", null).andExpect(status().isNotFound());
	}

	@Test
	void anAcceptedTravellerTakesAPlace() throws Exception {
		String id = shared(2);
		getAs(client, TRIPS + "/" + id).andExpect(jsonPath("$.data.mine").value("MEMBER"))
			.andExpect(jsonPath("$.data.memberCount").value(2));
		assertThat(notified(client, "TRIP_REQUEST_ACCEPTED")).hasSize(1);
		assertThat(ids(client, TRIPS + "/mine")).containsExactly(id);
		ask(omar, id).andExpect(status().isConflict()).andExpect(jsonPath("$.error.code").value("TRIP_FULL"));
		putAs(amina, TRIPS + "/" + id, body("Fès", 10, 3)).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.memberCount").value(2));
		ask(omar, id).andExpect(status().isOk());

		deleteAs(client, TRIPS + "/" + id + "/membership").andExpect(status().isOk());
		getAs(amina, TRIPS + "/" + id).andExpect(jsonPath("$.data.memberCount").value(1));
		getAs(client, TRIPS + "/" + id + "/messages").andExpect(status().isNotFound());
		ask(client, id).andExpect(status().isOk());
		deleteAs(amina, TRIPS + "/" + id + "/membership").andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("TRIP_ORGANISER_STAYS"));
	}

	@Test
	void theLastPlaceIsTakenOnce() throws Exception {
		String id = trip(amina, 2);
		ask(client, id).andExpect(status().isOk());
		ask(omar, id).andExpect(status().isOk());
		String john = memberId(amina, id, "John S.");
		String second = memberId(amina, id, "Omar K.");
		try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
			List<Callable<Integer>> both = List.of(
					() -> postAs(amina, TRIPS + "/" + id + "/members/" + john + "/accept", null).andReturn().getResponse().getStatus(),
					() -> postAs(amina, TRIPS + "/" + id + "/members/" + second + "/accept", null).andReturn().getResponse().getStatus());
			List<Integer> answers = new ArrayList<>();
			for (Future<Integer> f : pool.invokeAll(both)) {
				answers.add(f.get());
			}
			assertThat(answers).containsExactlyInAnyOrder(200, 409);
		}
		getAs(amina, TRIPS + "/" + id).andExpect(jsonPath("$.data.memberCount").value(2));
	}

	@Test
	void whoeverIsDeclinedOrTakenOutCannotAskAgain() throws Exception {
		String id = shared(4);
		ask(omar, id).andExpect(status().isOk());
		postAs(amina, TRIPS + "/" + id + "/members/" + memberId(amina, id, "Omar K.") + "/decline", null)
			.andExpect(status().isOk());
		assertThat(notified(omar, "TRIP_REQUEST_DECLINED")).hasSize(1);
		ask(omar, id).andExpect(status().isConflict()).andExpect(jsonPath("$.error.code").value("TRIP_REQUEST_REFUSED"));

		String john = memberId(amina, id, "John S.");
		deleteAs(client, TRIPS + "/" + id + "/members/" + john).andExpect(status().isNotFound());
		deleteAs(amina, TRIPS + "/" + id + "/members/" + john).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.length()").value(1));
		assertThat(notified(client, "TRIP_MEMBER_REMOVED")).hasSize(1);
		ask(client, id).andExpect(status().isConflict());
	}

	long mails(User to, String template) {
		return mongo.getCollection(Collections.MAIL_OUTBOX)
			.countDocuments(new org.bson.Document("recipient", to.getEmail()).append("template", template));
	}

	// ── What the organiser changes ───────────────────────────────────────────

	@Test
	void theMembersSayWhetherTheyStillComeWhenTheTripChanges() throws Exception {
		String id = shared(4);
		assertThat(mails(amina, "TRIP_REQUEST")).isEqualTo(1);
		assertThat(mails(client, "TRIP_ACCEPTED")).isEqualTo(1);
		putAs(amina, TRIPS + "/" + id, body("Fès", 10, 5)).andExpect(status().isOk());
		assertThat(notified(client, "TRIP_CHANGED")).as("more places: nothing to accept").isEmpty();

		putAs(amina, TRIPS + "/" + id, body("Safi", 12, 5)).andExpect(jsonPath("$.data.changeToAccept").value(false));
		assertThat(notified(client, "TRIP_CHANGED")).hasSize(1);
		assertThat(mails(client, "TRIP_CHANGED")).isEqualTo(1);
		getAs(client, TRIPS + "/" + id).andExpect(jsonPath("$.data.changeToAccept").value(true));
		getAs(amina, TRIPS + "/" + id + "/members").andExpect(jsonPath("$.data[1].changeToAccept").value(true));
		postAs(omar, TRIPS + "/" + id + "/change/accept", null).andExpect(status().isNotFound());
		postAs(client, TRIPS + "/" + id + "/change/accept", null).andExpect(jsonPath("$.data.changeToAccept").value(false));

		postAs(amina, TRIPS + "/" + id + "/close", null).andExpect(status().isOk());
		postAs(amina, TRIPS + "/" + id + "/close", null).andExpect(status().isOk());
		assertThat(notified(client, "TRIP_CLOSED")).hasSize(1);
		assertThat(mails(client, "TRIP_CLOSED")).isEqualTo(1);
	}

	@Test
	void theOrganiserGivesTheGroupThenLeaves() throws Exception {
		String id = shared(4);
		ask(omar, id).andExpect(status().isOk());
		String members = TRIPS + "/" + id + "/members/";
		postAs(client, members + memberId(client, id, "John S.") + "/organiser", null).andExpect(status().isNotFound());
		postAs(amina, members + memberId(amina, id, "Omar K.") + "/organiser", null).andExpect(status().isConflict());
		postAs(amina, members + memberId(amina, id, "John S.") + "/organiser", null).andExpect(status().isOk());
		assertThat(notified(client, "TRIP_ORGANISER_GIVEN")).hasSize(1);
		getAs(client, TRIPS + "/" + id).andExpect(jsonPath("$.data.organisedByMe").value(true));
		deleteAs(amina, TRIPS + "/" + id + "/membership").andExpect(status().isOk());
		assertThat(notified(client, "TRIP_MEMBER_LEFT")).hasSize(1);
		accept(client, id, "Omar K.").andExpect(status().isOk());
	}

	// ── Talk ─────────────────────────────────────────────────────────────────

	@Test
	void theDiscussionIsReadByItsMembersOnly() throws Exception {
		String id = shared(4);
		String first = say(amina, id, "Hello");
		String second = say(amina, id, "Anyone for pottery?");
		assertThat(notified(client, "TRIP_MESSAGE_RECEIVED")).as("one for a burst").hasSize(1);
		getAs(client, TRIPS + "/" + id).andExpect(jsonPath("$.data.unread").value(2));
		getAs(client, TRIPS + "/" + id + "/messages").andExpect(jsonPath("$.data[0].body").value("Hello"))
			.andExpect(jsonPath("$.data[0].name").value("Amina B."))
			.andExpect(jsonPath("$.data[0].mine").value(false));
		getAs(client, TRIPS + "/" + id).andExpect(jsonPath("$.data.unread").value(0));
		assertThat(ids(client, TRIPS + "/" + id + "/messages?after=" + first)).containsExactly(second);
		assertThat(ids(client, TRIPS + "/" + id + "/messages?before=" + second)).containsExactly(first);
		getAs(omar, TRIPS + "/" + id + "/messages").andExpect(status().isNotFound());
		postAs(omar, TRIPS + "/" + id + "/messages", "{\"body\":\"Hi\"}").andExpect(status().isNotFound());
		getAs(support, TRIPS + "/" + id + "/messages").andExpect(status().isForbidden());

		postAs(amina, TRIPS + "/" + id + "/close", null).andExpect(jsonPath("$.data.status").value("CLOSED"));
		assertThat(ids(client, TRIPS + "/" + id + "/messages")).as("still read").hasSize(2);
		postAs(client, TRIPS + "/" + id + "/messages", "{\"body\":\"Hi\"}").andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("TRIP_CLOSED"));
		assertThat(ids(null, PUBLIC)).isEmpty();
	}

	@Test
	void theMessagesAreErasedNinetyDaysAfterTheTrip() throws Exception {
		String id = shared(4);
		say(amina, id, "Hello");
		String reported = say(amina, id, "Send me money");
		postAs(client, "/api/account/reports", "{\"itemType\":\"TRIP_MESSAGE\",\"itemId\":\"" + reported
				+ "\",\"reason\":\"OFFENSIVE\"}").andExpect(status().isCreated());
		java.time.LocalDate end = mongo.findById(id, TripGroup.class).getEndDate();
		assertThat(discussions.erase(end.plusDays(90))).isZero();
		assertThat(discussions.erase(end.plusDays(91))).isEqualTo(1);
		assertThat(ids(client, TRIPS + "/" + id + "/messages")).as("staff have not decided").containsExactly(reported);
	}

	@Test
	void twoPeopleOneOfWhomBlockedTheOtherDoNotMeet() throws Exception {
		String id = shared(4);
		String hers = say(amina, id, "Hello");
		String his = say(client, id, "Hi");
		String aminaInIt = memberId(client, id, "Amina B.");
		postAs(client, TRIPS + "/" + id + "/members/" + aminaInIt + "/block", null).andExpect(status().isOk());
		assertThat(ids(client, TRIPS + "/" + id + "/messages")).containsExactly(his);
		assertThat(ids(amina, TRIPS + "/" + id + "/messages")).as("she is not told").containsExactly(hers, his);

		String another = trip(amina, 4);
		assertThat(ids(client, TRIPS)).isEmpty();
		getAs(client, TRIPS + "/" + another).andExpect(status().isNotFound());
		ask(client, another).andExpect(status().isNotFound());
		String johns = trip(client, 4);
		getAs(amina, TRIPS + "/" + johns).andExpect(status().isNotFound());
	}

	// ── Choose ───────────────────────────────────────────────────────────────

	ResultActions propose(User as, String trip, String json) throws Exception {
		return postAs(as, TRIPS + "/" + trip + "/proposals", json);
	}

	@Test
	void theGroupVotesAndTheOrganiserKeeps() throws Exception {
		String id = shared(4);
		String guideProposal = "{\"day\":null,\"kind\":\"GUIDE\",\"refId\":\"" + guideId + "\"}";
		String chosen = read(propose(client, id, guideProposal).andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.votes").value(1))
			.andExpect(jsonPath("$.data.voted").value(true)), "$.data.id");
		propose(amina, id, guideProposal).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("TRIP_PROPOSAL_EXISTS"));
		propose(amina, id, "{\"day\":4,\"kind\":\"NOTE\",\"title\":\"Tea\"}").andExpect(status().isBadRequest());
		propose(amina, id, "{\"day\":1,\"kind\":\"GUIDE\",\"refId\":\"" + "0".repeat(24) + "\"}")
			.andExpect(status().isBadRequest());
		propose(omar, id, guideProposal).andExpect(status().isNotFound());
		String tea = read(propose(amina, id, "{\"day\":2,\"kind\":\"NOTE\",\"title\":\"Tea\"}")
			.andExpect(status().isCreated()), "$.data.id");

		String vote = TRIPS + "/" + id + "/proposals/" + chosen + "/vote";
		putAs(amina, vote, null).andExpect(jsonPath("$.data.votes").value(2));
		putAs(amina, vote, null).andExpect(jsonPath("$.data.votes").value(2));
		deleteAs(amina, vote).andExpect(jsonPath("$.data.votes").value(1)).andExpect(jsonPath("$.data.voted").value(false));

		postAs(client, TRIPS + "/" + id + "/itinerary", null).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("TRIP_NOTHING_KEPT"));
		String kept = TRIPS + "/" + id + "/proposals/" + chosen + "/kept";
		putAs(client, kept, "{\"kept\":true}").andExpect(status().isForbidden());
		putAs(amina, kept, "{\"kept\":true}").andExpect(jsonPath("$.data.kept").value(true));
		putAs(amina, TRIPS + "/" + id + "/proposals/" + tea + "/kept", "{\"kept\":true}").andExpect(status().isOk());

		String mine = read(postAs(client, TRIPS + "/" + id + "/itinerary", null).andExpect(status().isCreated()),
				"$.data.itineraryId");
		getAs(client, "/api/client/itineraries/" + mine).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.startDate").value(day.plusDays(10).toString()))
			.andExpect(jsonPath("$.data.days.length()").value(3))
			.andExpect(jsonPath("$.data.days[0].stops[0].kind").value("GUIDE"))
			.andExpect(jsonPath("$.data.days[1].stops[0].title").value("Tea"));
		getAs(amina, "/api/client/itineraries/" + mine).andExpect(status().isNotFound());

		deleteAs(client, TRIPS + "/" + id + "/proposals/" + tea).andExpect(status().isForbidden());
		deleteAs(amina, TRIPS + "/" + id + "/proposals/" + chosen).andExpect(status().isOk());
		assertThat(ids(client, TRIPS + "/" + id + "/proposals")).containsExactly(tea);
	}

	// ── Support ──────────────────────────────────────────────────────────────

	@Test
	void supportInvitesATravellerWhoAnswers() throws Exception {
		String id = trip(amina, 3);
		String invitation = "{\"email\":\"" + omar.getEmail() + "\"}";
		postAs(amina, STAFF + "/" + id + "/invitations", invitation).andExpect(status().isForbidden());
		postAs(user(Role.ADMIN_DATA), STAFF + "/" + id + "/invitations", invitation).andExpect(status().isForbidden());
		postAs(support, STAFF + "/" + id + "/invitations", "{\"email\":\"" + guide.getEmail() + "\"}")
			.andExpect(status().isNotFound());
		postAs(support, STAFF + "/" + id + "/invitations", invitation).andExpect(status().isOk());
		assertThat(notified(omar, "TRIP_INVITATION")).hasSize(1);
		getAs(amina, TRIPS + "/" + id).andExpect(jsonPath("$.data.memberCount").value(1));
		getAs(omar, TRIPS + "/" + id + "/messages").andExpect(status().isNotFound());
		postAs(omar, TRIPS + "/" + id + "/invitation/accept", "{\"adult\":true}").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.mine").value("MEMBER"))
			.andExpect(jsonPath("$.data.memberCount").value(2));
		postAs(client, TRIPS + "/" + id + "/invitation/accept", "{\"adult\":true}").andExpect(status().isNotFound());
	}

	@Test
	void supportHidesAGroupAndTakesSomeoneOut() throws Exception {
		String id = shared(4);
		getAs(support, STAFF + "/summary").andExpect(jsonPath("$.data.open").value(1))
			.andExpect(jsonPath("$.data.travellers").value(2));
		getAs(support, STAFF + "?q=artisans").andExpect(jsonPath("$.data[0].organiser.email").value(amina.getEmail()));
		getAs(client, STAFF).andExpect(status().isForbidden());

		postAs(support, STAFF + "/" + id + "/hide", "{\"reason\":\" \"}").andExpect(status().isBadRequest());
		postAs(support, STAFF + "/" + id + "/hide", "{\"reason\":\"Advertising\"}").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.onSite").value(false));
		assertThat(notified(amina, "TRIP_HIDDEN")).hasSize(1);
		assertThat(ids(null, PUBLIC)).isEmpty();
		getAs(null, PUBLIC + "/" + id).andExpect(status().isNotFound());
		getAs(client, TRIPS + "/" + id).andExpect(jsonPath("$.data.hiddenReason").value("Advertising"));
		postAs(client, TRIPS + "/" + id + "/messages", "{\"body\":\"Hi\"}").andExpect(status().isConflict());
		postAs(support, STAFF + "/" + id + "/unhide", null).andExpect(jsonPath("$.data.onSite").value(true));

		List<String> john = read(getAs(support, STAFF + "/" + id + "/members"), "$.data[?(@.organiser == false)].id");
		deleteAs(support, STAFF + "/" + id + "/members/" + john.getFirst()).andExpect(status().isOk());
		getAs(support, STAFF + "/" + id).andExpect(jsonPath("$.data.memberCount").value(1));
	}

	@Test
	void aReportedMessageIsReadAndHiddenByStaff() throws Exception {
		String id = shared(4);
		String message = say(client, id, "Send me money");
		String report = "{\"itemType\":\"TRIP_MESSAGE\",\"itemId\":\"" + message + "\",\"reason\":\"OFFENSIVE\"}";
		postAs(omar, "/api/account/reports", report).andExpect(status().isNotFound());
		postAs(amina, "/api/account/reports", report).andExpect(status().isCreated());
		List<String> cases = read(getAs(support, "/api/admin/report-cases"), "$.data[*].id");
		getAs(support, "/api/admin/report-cases/" + cases.getFirst())
			.andExpect(jsonPath("$.data.copies[0].text").value("Send me money"));
		postAs(support, "/api/admin/report-cases/" + cases.getFirst() + "/hide", "{\"reason\":\"Fraud\"}")
			.andExpect(status().isOk());
		getAs(amina, TRIPS + "/" + id + "/messages").andExpect(jsonPath("$.data[0].hidden").value(true))
			.andExpect(jsonPath("$.data[0].body").doesNotExist());
	}

	@Test
	void aGroupIsReported() throws Exception {
		String id = trip(amina, 4);
		postAs(client, "/api/account/reports",
				"{\"itemType\":\"TRIP\",\"itemId\":\"" + id + "\",\"reason\":\"OFFENSIVE\"}")
			.andExpect(status().isCreated());
		List<String> cases = read(getAs(support, "/api/admin/report-cases"), "$.data[*].id");
		postAs(support, "/api/admin/report-cases/" + cases.getFirst() + "/hide", "{\"reason\":\"Fraud\"}")
			.andExpect(status().isOk());
		assertThat(ids(null, PUBLIC)).isEmpty();
	}

	// ── The end of an account ────────────────────────────────────────────────

	@Test
	void aSuspendedOrganisersGroupComesBackWithThem() throws Exception {
		String id = trip(amina, 4);
		postAs(admin, "/api/admin/clients/" + clientId(amina) + "/suspend", "{}").andExpect(status().isOk());
		assertThat(ids(null, PUBLIC)).isEmpty();
		postAs(admin, "/api/admin/clients/" + clientId(amina) + "/reactivate", null).andExpect(status().isOk());
		assertThat(ids(null, PUBLIC)).containsExactly(id);
	}

	@Test
	void aClosedAccountLeavesItsGroups() throws Exception {
		String id = shared(4);
		String his = say(client, id, "Hi");
		say(amina, id, "Hello");
		propose(client, id, "{\"day\":1,\"kind\":\"NOTE\",\"title\":\"Tea\"}").andExpect(status().isCreated());
		String hers = read(propose(amina, id, "{\"day\":1,\"kind\":\"NOTE\",\"title\":\"Walk\"}"), "$.data.id");
		putAs(client, TRIPS + "/" + id + "/proposals/" + hers + "/vote", null).andExpect(status().isOk());

		deleteAs(admin, "/api/admin/clients/" + clientId(client)).andExpect(status().isOk());
		getAs(amina, TRIPS + "/" + id).andExpect(jsonPath("$.data.memberCount").value(1));
		assertThat(ids(amina, TRIPS + "/" + id + "/messages")).hasSize(1).doesNotContain(his);
		getAs(amina, TRIPS + "/" + id + "/proposals").andExpect(jsonPath("$.data.length()").value(1))
			.andExpect(jsonPath("$.data[0].votes").value(1));

		deleteAs(admin, "/api/admin/clients/" + clientId(amina)).andExpect(status().isOk());
		assertThat(ids(null, PUBLIC)).isEmpty();
		assertThat(mongo.getCollection(Collections.TRIP_MESSAGES).countDocuments()).isZero();
		assertThat(mongo.getCollection(Collections.TRIP_MEMBERS).countDocuments()).isZero();
	}
}
