package ma.marocsphere.modules.bookings;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.common.Address;
import ma.marocsphere.core.common.PublicationStatus;
import ma.marocsphere.modules.artisans.models.Artisan;
import ma.marocsphere.modules.artisans.models.Craft;
import ma.marocsphere.modules.artisans.repositories.ArtisanRepository;
import ma.marocsphere.modules.bookings.models.Reservation;
import ma.marocsphere.modules.bookings.services.BookingService;
import ma.marocsphere.modules.bookings.services.ReservationService;
import ma.marocsphere.modules.bookings.services.SlotCalculator;
import ma.marocsphere.modules.catalog.models.Product;
import ma.marocsphere.modules.catalog.models.WorkshopOption;
import ma.marocsphere.modules.catalog.repositories.ProductRepository;
import ma.marocsphere.modules.clients.models.Client;
import ma.marocsphere.modules.clients.repositories.ClientRepository;
import ma.marocsphere.modules.experiences.models.Experience;
import ma.marocsphere.modules.experiences.repositories.ExperienceRepository;
import ma.marocsphere.modules.guides.models.CertificationStatus;
import ma.marocsphere.modules.guides.models.Guide;
import ma.marocsphere.modules.guides.models.PrivateTour;
import ma.marocsphere.modules.guides.repositories.GuideRepository;
import ma.marocsphere.modules.payments.models.Payment;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.support.ApiTest;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Bookings tests' world: an artisan with a 2-hour workshop for 4 (200 MAD a person), a listed
 * guide with a 3-hour experience for 8 (300 MAD) and a private tour (150 MAD an hour, 2–8 h), all
 * open every day, and a client. {@link #day} is 3 days ahead, so its sessions are beyond the
 * 48-hour free cancellation.
 */
public abstract class BookingApiTest extends ApiTest {

	@Autowired
	protected ArtisanRepository artisans;

	@Autowired
	protected ProductRepository products;

	@Autowired
	protected GuideRepository guides;

	@Autowired
	protected ExperienceRepository experiences;

	@Autowired
	protected ClientRepository clients;

	@Autowired
	protected BookingService bookings;

	@Autowired
	protected ReservationService reservations;

	protected User artisan;

	protected User guide;

	protected User client;

	protected String productId;

	protected String experienceId;

	protected String guideId;

	protected LocalDate day;

	@BeforeEach
	protected void aBookableWorld() throws Exception {
		artisan = user(Role.ARTISAN);
		String artisanId = artisans.save(new Artisan(artisan.getId(), Craft.POTTERY, "Safi", null, false)).getId();
		Product product = new Product(artisanId);
		product.setName("Tajine workshop");
		product.setStatus(PublicationStatus.PUBLISHED);
		product.setWorkshop(new WorkshopOption(true, 20_000L, "MAD", 120, 4, 24, "Turn a bowl",
				new Address(null, "Atelier Fatima", "+212600000001", "12 rue des potiers", null, "Safi", "46000", "MA",
						null)));
		productId = products.save(product).getId();

		guide = user(Role.GUIDE);
		Guide g = new Guide(guide.getId(), "Marrakech", List.of("fr"));
		g.setCertificationStatus(CertificationStatus.CERTIFIED);
		g.setAvailable(true);
		g.setPrivateTour(new PrivateTour(true, 15_000L, "MAD", 2, 8, 24));
		guideId = guides.save(g).getId();
		Experience e = new Experience(guideId, true);
		e.setTitle("Médina walk");
		e.setCity("Marrakech");
		e.setMeetingPoint("Café de France");
		e.setDurationMinutes(180);
		e.setMaxParticipants(8);
		e.setPricePerPerson(30_000L);
		e.setStatus(PublicationStatus.PUBLISHED);
		experienceId = experiences.save(e).getId();

		client = client();
		day = LocalDate.now(SlotCalculator.ZONE).plusDays(3);

		putAs(artisan, "/api/artisan/products/" + productId + "/availability", week("09:00", "17:00"))
			.andExpect(status().isOk());
		putAs(guide, "/api/guide/experiences/" + experienceId + "/availability",
				week("09:00", "12:00", "14:00", "17:00"))
			.andExpect(status().isOk());
		putAs(guide, "/api/guide/private-tour/availability", week("08:00", "18:00")).andExpect(status().isOk());
	}

	/** A client account with its profile and a phone. */
	protected User client() {
		User c = user(Role.CLIENT);
		c.setPhone("+212611223344");
		users.save(c);
		clients.save(new Client(c.getId()));
		return c;
	}

	protected static String week(String... times) {
		return "{\"weekly\":" + windows(times) + "}";
	}

	/** The same windows ({@code start, end, start, end…}) every day. */
	protected static String windows(String... times) {
		StringBuilder sb = new StringBuilder("[");
		for (int d = 0; d < 7; d++) {
			for (int i = 0; i < times.length; i += 2) {
				sb.append(sb.length() == 1 ? "" : ",")
					.append("{\"dayOfWeek\":%d,\"start\":\"%s\",\"end\":\"%s\"}".formatted(d, times[i], times[i + 1]));
			}
		}
		return sb.append("]").toString();
	}

	/** The local time of {@link #day}, as the API's instant. */
	protected String at(String localTime) {
		return day.atTime(java.time.LocalTime.parse(localTime)).atZone(SlotCalculator.ZONE).toInstant().toString();
	}

	protected List<Map<String, Object>> slots(String type, String id) throws Exception {
		return read(getAs(null, "/api/public/offerings/" + type + "/" + id + "/slots?from=" + day + "&to=" + day)
			.andExpect(status().isOk()), "$.data.slots");
	}

	protected ResultActions book(User as, String type, String id, String startAt, Integer participants, Integer hours)
			throws Exception {
		return postAs(as, "/api/client/reservations", """
				{"offeringType":"%s","offeringId":"%s","startAt":"%s","participants":%s,"hours":%s,"message":"Hello"}"""
			.formatted(type, id, startAt, participants, hours));
	}

	/** Booked and paid: waiting for the provider. Returns the reservation id. */
	protected String bookAndPay(User as, String type, String id, String startAt, Integer participants, Integer hours)
			throws Exception {
		ResultActions created = book(as, type, id, startAt, participants, hours).andExpect(status().isCreated());
		pay(read(created, "$.data.payment.clientSecret"), "SUCCEEDED").andExpect(status().isOk());
		return read(created, "$.data.reservation.id");
	}

	protected ResultActions pay(String clientSecret, String result) throws Exception {
		return postAs(null, "/api/public/fake-payments/confirm",
				"{\"clientSecret\":\"%s\",\"result\":\"%s\"}".formatted(clientSecret, result));
	}

	/** Booked, paid and accepted by the artisan: a 2-person workshop at 09:00 on {@link #day}. */
	protected String confirmedWorkshop() throws Exception {
		String id = bookAndPay(client, "WORKSHOP", productId, at("09:00"), 2, null);
		postAs(artisan, "/api/artisan/reservations/" + id + "/accept", null).andExpect(status().isOk());
		return id;
	}

	protected Reservation reservation(String id) {
		return mongo.findById(id, Reservation.class);
	}

	protected Payment paymentOf(String reservationId) {
		return mongo.findById(reservation(reservationId).getPaymentId(), Payment.class);
	}

	/** Moves a booking in time, as if it had been made earlier. */
	protected void shift(String id, Instant startAt, Instant endAt) {
		mongo.updateFirst(Query.query(Criteria.where("_id").is(id)),
				new Update().set("startAt", startAt).set("endAt", endAt), Reservation.class);
	}
}
