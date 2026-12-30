package ma.marocsphere.modules.network;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.modules.bookings.BookingApiTest;
import ma.marocsphere.modules.bookings.services.SlotCalculator;
import ma.marocsphere.modules.departures.models.Departure;
import ma.marocsphere.modules.network.models.DepartureReceipt;
import ma.marocsphere.modules.network.models.Partner;
import ma.marocsphere.modules.users.models.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** The host proposes, the agency sells, the animator receives: links, codes, receipts and results (D-216). */
class NetworkTests extends BookingApiTest {

	static final String SPACE = "/api/public/network";

	static final String STAFF = "/api/admin/network";

	static final String CLIENT = "/api/client/departures/";

	static final String GUIDE_SHARE = "{\"role\":\"GUIDE\",\"amount\":40000,\"per\":\"GROUP\",\"shown\":false}";

	static final String WORKSHOP_SHARE = "{\"role\":\"WORKSHOP\",\"amount\":15000,\"per\":\"PERSON\",\"shown\":true}";

	User admin;

	User support;

	User amina;

	String departure;

	@BeforeEach
	void aDepartureOnTheSite() throws Exception {
		admin = user(Role.ADMIN);
		support = user(Role.SUPPORT);
		amina = client();
		departure = read(postAs(guide, "/api/guide/departures", body(37_500)).andExpect(status().isCreated()), "$.data.id");
		postAs(admin, "/api/admin/departures/" + departure + "/approve", null).andExpect(status().isOk());
	}

	String body(long price) {
		return """
				{"title":"Une matinée à l'atelier","description":"À petits pas","city":"Marrakech","meetingPoint":"Café de France",
				 "startDate":"%s","startTime":"09:30","endDate":"%s","decideBy":"%s","minPeople":2,"maxPeople":8,
				 "pricePerPerson":%d,"included":["Le guide"],"programme":[{"day":1,"title":"Poterie"}],"languages":["fr"]}"""
			.formatted(day.plusDays(20), day.plusDays(20), day.plusDays(10), price);
	}

	String partner(String kind, String more) throws Exception {
		return read(postAs(admin, STAFF + "/partners",
				"{\"kind\":\"" + kind + "\",\"partner\":{\"name\":\"" + kind + "\",\"city\":\"Marrakech\"" + more + "}}")
			.andExpect(status().isCreated()), "$.data.id");
	}

	String key(String partnerId) throws Exception {
		return read(postAs(admin, STAFF + "/partners/" + partnerId + "/key", null).andExpect(status().isOk()), "$.data.key");
	}

	ResultActions with(String key, MockHttpServletRequestBuilder request) throws Exception {
		return call(request.header("X-Partner-Key", key), (User) null);
	}

	ResultActions send(String key, MockHttpServletRequestBuilder request, String json) throws Exception {
		return with(key, withJson(request, json));
	}

	ResultActions join(User as, int people, String more) throws Exception {
		return postAs(as, CLIENT + departure + "/seat", "{\"people\":" + people + ",\"adult\":true" + more + "}")
			.andExpect(status().isOk());
	}

	ResultActions deal(String agency, String animator, String shares) throws Exception {
		return putAs(admin, STAFF + "/departures/" + departure, "{\"agencyId\":%s,\"animatorId\":%s,\"shares\":[%s]}"
			.formatted(agency == null ? null : "\"" + agency + "\"", animator == null ? null : "\"" + animator + "\"", shares));
	}

	String agency() throws Exception {
		return partner("AGENCY", ",\"licenceNumber\":\"12/2020\",\"licenceVerifiedOn\":\"" + today().minusDays(1) + "\"");
	}

	static LocalDate today() {
		return LocalDate.now(SlotCalculator.ZONE);
	}

	/** Its day has come. */
	void theDay() {
		mongo.updateMulti(new Query(),
				new Update().set("startDate", today()).set("endDate", today()).set("startTime", "00:00")
					.set("decideBy", today().minusDays(3)),
				Departure.class);
	}

	@Test
	void theHostReadsWhoCameWithTheirCode() throws Exception {
		String id = partner("HOST", "");
		getAs(support, STAFF + "/partners/" + id).andExpect(jsonPath("$.data.code").value("HOTE-MARRAKECH-001"))
			.andExpect(jsonPath("$.data.hasLink").value(false));
		String key = key(id);
		getAs(null, SPACE + "/codes/hote-marrakech-001").andExpect(jsonPath("$.data.name").value("HOST"));

		join(client, 2, ",\"via\":\"HOTE-MARRAKECH-001\",\"shareName\":true")
			.andExpect(jsonPath("$.data.mine.proposedBy").value("HOST"));
		join(amina, 1, ",\"via\":\"HOTE-MARRAKECH-001\"");
		join(client(), 1, ",\"via\":\"UNKNOWN\"").andExpect(jsonPath("$.data.mine.proposedBy").doesNotExist());

		with(key, get(SPACE + "/me")).andExpect(jsonPath("$.data.people").value(3))
			.andExpect(jsonPath("$.data.departures").value(1));
		with(key, get(SPACE + "/departures")).andExpect(jsonPath("$.data").value(hasSize(1)))
			.andExpect(jsonPath("$.data[0].people").value(3))
			.andExpect(jsonPath("$.data[0].travellers").value(hasSize(2)))
			.andExpect(jsonPath("$.data[0].travellers[0].name").value(client.getFirstName()))
			.andExpect(jsonPath("$.data[0].travellers[1].name").doesNotExist());
	}

	@Test
	void anOldLinkASuspendedPartnerAndNoLinkOpenNothing() throws Exception {
		String id = partner("AMBASSADOR", "");
		String first = key(id);
		String second = key(id);
		assertThat(mongo.findOne(new Query(), Partner.class).getKeyAt()).isNotNull();
		assertThat(mongo.getCollection("network_partners").find().first().toJson()).doesNotContain(second);
		with(first, get(SPACE + "/me")).andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("NETWORK_KEY_INVALID"));
		getAs(null, SPACE + "/me").andExpect(status().isForbidden());
		with(second, get(SPACE + "/me")).andExpect(status().isOk());
		postAs(admin, STAFF + "/partners/" + id + "/suspend", "{\"text\":\"Guide sans carte\"}").andExpect(status().isOk());
		with(second, get(SPACE + "/me")).andExpect(status().isForbidden());
		getAs(null, SPACE + "/codes/AMB-MARRAKECH-001").andExpect(status().isNotFound());
		postAs(admin, STAFF + "/partners/" + id + "/resume", null).andExpect(status().isOk());
		with(second, get(SPACE + "/me")).andExpect(status().isOk());
	}

	@Test
	void onlyALicensedAgencySellsAndItAgreesFirst() throws Exception {
		String unread = partner("AGENCY", ",\"licenceNumber\":\"99\"");
		deal(unread, null, GUIDE_SHARE).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("NETWORK_PARTNER_NOT_READY"));
		String agency = agency();
		String key = key(agency);
		deal(agency, null, GUIDE_SHARE + "," + WORKSHOP_SHARE).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.accepted").value(false))
			.andExpect(jsonPath("$.data.atMinimum.income").value(75_000))
			.andExpect(jsonPath("$.data.atMinimum.paidOut").value(70_000))
			.andExpect(jsonPath("$.data.atMinimum.left").value(5_000));
		getAs(null, "/api/public/departures/" + departure).andExpect(jsonPath("$.data.seller").doesNotExist());

		with(key, post(SPACE + "/departures/" + departure + "/accept")).andExpect(jsonPath("$.data.accepted").value(true));
		getAs(null, "/api/public/departures/" + departure).andExpect(jsonPath("$.data.seller.licenceNumber").value("12/2020"));

		deal(agency, null, WORKSHOP_SHARE).andExpect(jsonPath("$.data.accepted").value(false));
		with(key, post(SPACE + "/departures/" + departure + "/accept")).andExpect(status().isOk());
		putAs(guide, "/api/guide/departures/" + departure, body(40_000)).andExpect(status().isOk());
		getAs(null, "/api/public/departures/" + departure).andExpect(jsonPath("$.data.seller").doesNotExist());
	}

	@Test
	void noCommissionBeforeTheMinistryAnswers() throws Exception {
		deal(null, null, "{\"role\":\"PROPOSER\",\"amount\":5000,\"per\":\"PERSON\",\"shown\":true}")
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("NETWORK_COMMISSION_NOT_ALLOWED"));
		deal(null, null, "{\"role\":\"PLATFORM\",\"amount\":2500,\"per\":\"PERSON\",\"shown\":true}").andExpect(status().isConflict());
		deal(null, null, "{\"role\":\"PROPOSER\",\"amount\":0,\"per\":\"PERSON\",\"shown\":true}").andExpect(status().isOk());
	}

	@Test
	void theAgencyGivesReceiptsAndPaysTheOthers() throws Exception {
		partner("HOST", "");
		String agency = agency();
		String key = key(agency);
		deal(agency, null, GUIDE_SHARE + "," + WORKSHOP_SHARE).andExpect(status().isOk());
		with(key, post(SPACE + "/departures/" + departure + "/accept")).andExpect(status().isOk());
		join(client, 2, ",\"via\":\"HOTE-MARRAKECH-001\"");
		String seat = read(with(key, get(SPACE + "/departures")), "$.data[0].travellers[0].seatId");
		String here = SPACE + "/departures/" + departure;
		send(key, post(here + "/seats/" + seat + "/receipt"), "{\"people\":2}").andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("DEPARTURE_NOT_YET"));

		theDay();
		send(key, post(here + "/seats/" + seat + "/receipt"), "{\"people\":3}").andExpect(status().isBadRequest());
		String receipt = read(send(key, post(here + "/seats/" + seat + "/receipt"), "{\"people\":2}").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.travellers[0].present").value(2)), "$.data.travellers[0].receipt.id");
		send(key, post(here + "/seats/" + seat + "/receipt"), "{\"people\":2}").andExpect(status().isConflict());

		getAs(client, CLIENT + departure).andExpect(jsonPath("$.data.mine.hasReceipt").value(true));
		getAs(client, CLIENT + departure + "/receipt").andExpect(jsonPath("$.data.total").value(75_000))
			.andExpect(jsonPath("$.data.number").value("AGE-MARRAKECH-001-00001"))
			// The guide did not agree that travellers read theirs; the host's is always told, even 0.
			.andExpect(jsonPath("$.data.lines[*].role").value(contains("PROPOSER", "WORKSHOP")))
			.andExpect(jsonPath("$.data.lines[0].amount").value(0));
		getAs(amina, CLIENT + departure + "/receipt").andExpect(status().isNotFound());

		send(key, post(SPACE + "/receipts/" + receipt + "/cancel"), "{\"text\":\"Erreur\"}").andExpect(status().isOk());
		getAs(client, CLIENT + departure + "/receipt").andExpect(status().isNotFound());
		send(key, post(here + "/seats/" + seat + "/receipt"), "{\"people\":1}").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.travellers[0].receipt.number").value("AGE-MARRAKECH-001-00002"))
			.andExpect(jsonPath("$.data.cancelledReceipts").value(hasSize(1)));

		send(key, put(here + "/shares/GUIDE"), "{\"paidOn\":\"" + today() + "\"}").andExpect(status().isOk());
		getAs(support, STAFF + "/results?from=" + today().minusDays(1) + "&to=" + today())
			.andExpect(jsonPath("$.data.guaranteed").value(1))
			.andExpect(jsonPath("$.data.present").value(2))
			.andExpect(jsonPath("$.data.received").value(37_500))
			.andExpect(jsonPath("$.data.sharesToPay").value(2))
			.andExpect(jsonPath("$.data.sharesPaid").value(1))
			.andExpect(jsonPath("$.data.partners").value(hasSize(2)));

		String clientId = clients.findByUserId(client.getId()).orElseThrow().getId();
		deleteAs(admin, "/api/admin/clients/" + clientId).andExpect(status().isOk());
		assertThat(mongo.count(new Query(), DepartureReceipt.class)).as("the agency keeps its accounts").isEqualTo(2);
		assertThat(mongo.getCollection("departure_receipts").countDocuments(new org.bson.Document("userId",
				new org.bson.Document("$exists", true)))).isZero();
	}

	@Test
	void theAnimatorNotesWhoCameAndNothingElse() throws Exception {
		String untrained = partner("ANIMATOR", "");
		deal(null, untrained, "").andExpect(status().isConflict());
		String id = partner("ANIMATOR", ",\"trainedOn\":\"" + today() + "\"");
		String key = key(id);
		with(key, get(SPACE + "/departures")).andExpect(jsonPath("$.data").value(hasSize(0)));
		deal(null, id, GUIDE_SHARE + ",{\"role\":\"ANIMATOR\",\"amount\":20000,\"per\":\"GROUP\",\"shown\":false}")
			.andExpect(status().isOk());
		join(client, 2, "");
		String seat = read(with(key, get(SPACE + "/departures"))
			.andExpect(jsonPath("$.data[0].shares[*].role").value(contains("ANIMATOR"))), "$.data[0].travellers[0].seatId");
		theDay();
		String here = SPACE + "/departures/" + departure;
		send(key, put(here + "/seats/" + seat + "/presence"), "{\"people\":1}").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.travellers[0].present").value(1));
		send(key, put(here + "/seats/" + seat + "/presence"), "{\"people\":5}").andExpect(status().isBadRequest());
		send(key, post(here + "/seats/" + seat + "/receipt"), "{\"people\":1}").andExpect(status().isForbidden());
		with(key, post(here + "/accept")).andExpect(status().isForbidden());
		String host = key(partner("HOST", ""));
		send(host, put(here + "/seats/" + seat + "/presence"), "{\"people\":1}").andExpect(status().isForbidden());
	}

	@Test
	void theHostReadsTheReviewWhenTheTravellerAgrees() throws Exception {
		String key = key(partner("HOST", ""));
		join(client, 1, ",\"via\":\"HOTE-MARRAKECH-001\"");
		join(amina, 1, ",\"via\":\"HOTE-MARRAKECH-001\"");
		String review = "{\"rating\":5,\"text\":\"Superbe\",\"priceAsShown\":true,\"forProposer\":true}";
		postAs(client, CLIENT + departure + "/review", review).andExpect(status().isConflict());
		theDay();
		postAs(client, CLIENT + departure + "/review", review).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.mine.reviewable").value(false));
		postAs(client, CLIENT + departure + "/review", review).andExpect(status().isConflict());
		postAs(amina, CLIENT + departure + "/review",
				"{\"rating\":2,\"text\":\"Plus cher\",\"priceAsShown\":false,\"forProposer\":false}")
			.andExpect(status().isOk());
		with(key, get(SPACE + "/departures")).andExpect(jsonPath("$.data[0].reviews[*].text").value(contains("Superbe")));
		getAs(support, STAFF + "/results?from=" + today() + "&to=" + today())
			.andExpect(jsonPath("$.data.priceDifferences").value(1))
			.andExpect(jsonPath("$.data.averageRating").value(3.5));
	}

	@Test
	void aReportIsReadByStaffWhoMayPauseTheDeparture() throws Exception {
		String key = key(partner("HOST", ""));
		join(client, 2, "");
		send(key, post(SPACE + "/departures/" + departure + "/reports"), "{\"text\":\"Le guide emmène ailleurs\"}")
			.andExpect(status().isOk());
		getAs(null, "/api/public/departures/" + departure).andExpect(status().isOk());
		String report = read(getAs(support, STAFF + "/reports?open=true").andExpect(jsonPath("$.data").value(hasSize(1))),
				"$.data[0].id");

		postAs(support, "/api/admin/departures/" + departure + "/pause", null).andExpect(status().isOk());
		getAs(null, "/api/public/departures/" + departure).andExpect(status().isNotFound());
		getAs(client, CLIENT + departure).andExpect(jsonPath("$.data.paused").value(true));
		postAs(amina, CLIENT + departure + "/seat", "{\"people\":1,\"adult\":true}").andExpect(status().isNotFound());
		postAs(support, "/api/admin/departures/" + departure + "/resume", null).andExpect(status().isOk());
		getAs(null, "/api/public/departures/" + departure).andExpect(status().isOk());

		postAs(admin, STAFF + "/reports/" + report + "/close", "{\"text\":\"Vu avec le guide\"}").andExpect(status().isOk());
		getAs(support, STAFF + "/reports?open=true").andExpect(jsonPath("$.data").value(hasSize(0)));
	}

	/** Whoever asks is a person to answer: what they wrote leaves with the answer (D-217). */
	@Test
	void anApplicationBecomesAPartnerOrLeaves() throws Exception {
		String asks = "{\"kind\":\"AGENCY\",\"name\":\"Atlas\",\"city\":\"Agadir\",\"contact\":\"a@atlas.test\",\"licenceNumber\":\"7/2019\"}";
		postAs(null, SPACE + "/applications", asks.replace("a@atlas.test", " ")).andExpect(status().isBadRequest());
		postAs(null, SPACE + "/applications", asks).andExpect(status().isOk());
		postAs(null, SPACE + "/applications", asks.replace("Atlas", "Copie")).andExpect(status().isOk());
		getAs(client, STAFF + "/applications").andExpect(status().isForbidden());
		String first = read(getAs(support, STAFF + "/applications").andExpect(jsonPath("$.data").value(hasSize(2))), "$.data[0].id");
		postAs(support, STAFF + "/applications/" + first + "/accept", "{}").andExpect(status().isForbidden());
		postAs(admin, STAFF + "/applications/" + first + "/accept", "{}").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.code").value("AGE-AGADIR-001"))
			.andExpect(jsonPath("$.data.contact").value("a@atlas.test"))
			.andExpect(jsonPath("$.data.licenceNumber").value("7/2019"))
			.andExpect(jsonPath("$.data.licenceVerifiedOn").doesNotExist());
		String second = read(getAs(support, STAFF + "/applications").andExpect(jsonPath("$.data").value(hasSize(1))), "$.data[0].id");
		deleteAs(admin, STAFF + "/applications/" + second).andExpect(status().isOk());
		assertThat(mongo.getCollection("partner_applications").countDocuments()).isZero();
	}

	@Test
	void theTeamReadsWhatWaitsForThem() throws Exception {
		partner("AGENCY", "");
		getAs(admin, "/api/admin/stats/todo").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.items[?(@.kind=='LICENCE_TO_CHECK')].count").value(1))
			.andExpect(jsonPath("$.data.items[?(@.kind=='PARTNER_WITHOUT_LINK')].count").value(1))
			.andExpect(jsonPath("$.data.items[?(@.kind=='DEPARTURE_WITHOUT_AGENCY')].count").value(1))
			.andExpect(jsonPath("$.data.nextDepartures[0].id").value(departure))
			.andExpect(jsonPath("$.data.nextDepartures[0].hostOnSite").value(true))
			.andExpect(jsonPath("$.data.nextDepartures[0].sold").value(false));
		getAs(support, "/api/admin/stats/todo").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.items[?(@.kind=='LICENCE_TO_CHECK')]").isEmpty());
		getAs(client, "/api/admin/stats/todo").andExpect(status().isForbidden());
		String agency = agency();
		deal(agency, null, GUIDE_SHARE).andExpect(status().isOk());
		with(key(agency), post(SPACE + "/departures/" + departure + "/accept")).andExpect(status().isOk());
		getAs(admin, "/api/admin/stats/todo").andExpect(jsonPath("$.data.nextDepartures[0].sold").value(true))
			.andExpect(jsonPath("$.data.items[?(@.kind=='DEPARTURE_WITHOUT_AGENCY')]").isEmpty());
	}
}
