package ma.marocsphere.core.seed;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Arrays;
import java.util.Date;
import java.util.List;

import ma.marocsphere.TestcontainersConfiguration;
import ma.marocsphere.config.AppProperties;
import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.common.VisitPointRequest;
import ma.marocsphere.core.database.Collections;
import ma.marocsphere.modules.artisans.services.ArtisanService;
import ma.marocsphere.modules.bookings.models.ProviderType;
import ma.marocsphere.modules.bookings.models.Reservation;
import ma.marocsphere.modules.bookings.models.ReservationStatus;
import ma.marocsphere.modules.bookings.services.ReservationService;
import ma.marocsphere.modules.guides.services.GuideService;
import ma.marocsphere.modules.orders.services.OrderService;
import ma.marocsphere.modules.payouts.models.Earning;
import ma.marocsphere.modules.payouts.models.EarningStatus;
import ma.marocsphere.modules.payouts.models.Payout;
import ma.marocsphere.modules.payouts.services.EarningService;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class SeedRunnerTests {

	static final String PASSWORD = "seed-password-for-tests";

	@Autowired
	MongoTemplate mongo;

	@Autowired
	SeedRunner runner;

	@Autowired
	List<SeedSet> sets;

	@Autowired
	ReservationService reservations;

	@Autowired
	OrderService orders;

	@Autowired
	EarningService earningService;

	@Autowired
	ArtisanService artisans;

	@Autowired
	GuideService guides;

	@BeforeEach
	void cleanDatabase() {
		mongo.getDb().drop();
	}

	long count(String collection) {
		return mongo.getCollection(collection).countDocuments();
	}

	@Test
	void seedsOneAccountPerRoleWithProfiles() {
		SeedRunner.Result result = runner.run(false, PASSWORD);

		assertThat(result.ok()).isTrue();
		assertThat(result.sets()).extracting(SeedRunner.SetReport::id)
			.containsExactly("01-cooperatives", "02-accounts", "03-landmarks", "04-products",
					"05-experiences", "06-availability", "07-feedback", "08-messaging", "09-itineraries", "10-assistant",
					"11-cart", "12-payout-accounts", "13-preview-catalogue", "14-partner-activity", "15-visit-points",
					"16-community", "17-travel-groups", "18-departures", "19-passports", "20-network");
		List<String> roles = mongo.getCollection(Collections.USERS).distinct("role", String.class).into(new java.util.ArrayList<>());
		assertThat(roles).containsExactlyInAnyOrderElementsOf(Arrays.stream(Role.values()).map(Role::name).toList());
		assertThat(count(Collections.USERS)).isEqualTo(13);
		assertThat(count(Collections.CLIENTS)).isEqualTo(2);
		assertThat(count(Collections.ARTISANS)).isEqualTo(3);
		assertThat(count(Collections.GUIDES)).isEqualTo(2);
		assertThat(count(Collections.DMCS)).isEqualTo(1);
		assertThat(count(Collections.SUPPORT_AGENTS)).isEqualTo(1);
		assertThat(count(Collections.COOPERATIVES)).isEqualTo(3);
		assertThat(count(Collections.LANDMARKS)).isEqualTo(10);
		assertThat(count(Collections.PRODUCTS)).isEqualTo(6);
		assertThat(count(Collections.EXPERIENCES)).isEqualTo(4);
		assertThat(count(Collections.AVAILABILITY_RULES)).isEqualTo(7);
		assertThat(count(Collections.PLATFORM_REVIEWS)).isEqualTo(3);
		assertThat(count(Collections.FAVORITES)).isEqualTo(4);
		assertThat(count(Collections.CONVERSATIONS)).isEqualTo(2);
		assertThat(count(Collections.MESSAGES)).isEqualTo(4);
		assertThat(count(Collections.ITINERARIES)).isEqualTo(1);
		assertThat(count(Collections.ASSISTANT_CONVERSATIONS)).isEqualTo(1);
		assertThat(count(Collections.ASSISTANT_MESSAGES)).isEqualTo(4);
		assertThat(count(Collections.CARTS)).isEqualTo(1);
		assertThat(count(Collections.PAYOUT_ACCOUNTS)).isEqualTo(2);
		assertThat(count(Collections.RESERVATIONS)).as("only a preview has partner activity").isZero();
	}

	@Test
	void secondRunChangesNothing() {
		runner.run(false, PASSWORD);
		Document admin = mongo.getCollection(Collections.USERS).find(new Document("email", "admin@marocsphere.test")).first();

		SeedRunner.Result second = runner.run(false, "another-password-entirely");

		assertThat(second.ok()).isTrue();
		assertThat(second.sets()).allSatisfy(r -> assertThat(r.inserted()).isZero());
		Document again = mongo.getCollection(Collections.USERS).find(new Document("email", "admin@marocsphere.test")).first();
		assertThat(again).isEqualTo(admin); // same hash, same timestamps: not rewritten
	}

	@Test
	void neverOverwritesAnEditedDocument() {
		runner.run(false, PASSWORD);
		mongo.getCollection(Collections.USERS)
			.updateOne(new Document("email", "client1@marocsphere.test"), new Document("$set", new Document("firstName", "Edited")));

		runner.run(false, PASSWORD);

		Document client = mongo.getCollection(Collections.USERS).find(new Document("email", "client1@marocsphere.test")).first();
		assertThat(client.getString("firstName")).isEqualTo("Edited");
	}

	@Test
	void seededAccountsLogInWithSeedPassword() {
		runner.run(false, PASSWORD);
		Document guide = mongo.getCollection(Collections.USERS).find(new Document("email", "guide1@marocsphere.test")).first();

		assertThat(new BCryptPasswordEncoder().matches(PASSWORD, guide.getString("passwordHash"))).isTrue();
		assertThat(guide.get("createdAt")).isInstanceOf(Date.class);
	}

	@Test
	void profilesPointAtTheirUserAndCooperativeAsObjectIds() {
		runner.run(false, PASSWORD);
		Document artisan = mongo.getCollection(Collections.ARTISANS).find(new Document("_id", SeedIds.of(SeedIds.ARTISANS, 1))).first();

		assertThat(artisan.get("userId")).isEqualTo(SeedIds.of(SeedIds.USERS, 6));
		assertThat(artisan).as("the public filters read the key and the code")
			.containsEntry("cityKey", "safi")
			.containsEntry("craftCategory", "POTTERY");
		assertThat(artisan.get("cooperativeId")).isEqualTo(SeedIds.of(SeedIds.COOPERATIVES, 1));
		assertThat(mongo.getCollection(Collections.COOPERATIVES).countDocuments(new Document("_id", artisan.get("cooperativeId"))))
			.isEqualTo(1);
	}

	@Test
	void landmarksAreGeoJsonPointsWithLongitudeFirst() {
		runner.run(false, PASSWORD);
		Document jemaa = mongo.getCollection(Collections.LANDMARKS).find(new Document("_id", SeedIds.of(SeedIds.LANDMARKS, 1))).first();
		Document location = jemaa.get("location", Document.class);

		assertThat(location.getString("type")).isEqualTo("Point");
		assertThat(location.getList("coordinates", Double.class)).containsExactly(-7.9891, 31.6258);
	}

	@Test
	void dryRunWritesNothing() {
		SeedRunner.Result result = runner.run(true, PASSWORD);

		assertThat(result.ok()).isTrue();
		assertThat(result.sets()).anySatisfy(r -> assertThat(r.inserted()).isPositive());
		assertThat(count(Collections.USERS)).isZero();
		assertThat(count(Collections.LANDMARKS)).isZero();
	}

	@Test
	void refusesInProductionAndWritesNothing() {
		SeedRunner production = new SeedRunner(sets, mongo, new AppProperties("production"));

		SeedRunner.Result result = production.run(false, PASSWORD);

		assertThat(production.run(false, true, PASSWORD).ok()).isFalse(); // --preview opens nothing here
		assertThat(result.ok()).isFalse();
		assertThat(result.refusal()).contains("production");
		assertThat(mongo.getDb().listCollectionNames().into(new java.util.ArrayList<>())).isEmpty();
	}

	/** A preview is on the internet: nothing goes in unless it was asked for (D-201). */
	@Test
	void refusesInPreviewWithoutTheFlagAndWritesNothing() {
		SeedRunner.Result result = new SeedRunner(sets, mongo, new AppProperties("preview")).run(false, PASSWORD);

		assertThat(result.ok()).isFalse();
		assertThat(result.refusal()).contains("preview");
		assertThat(mongo.getDb().listCollectionNames().into(new java.util.ArrayList<>())).isEmpty();
	}

	@Test
	void aPreviewGetsTheCatalogueWithoutAnyStaffAccount() {
		SeedRunner.Result result = new SeedRunner(sets, mongo, new AppProperties("preview")).run(false, true, PASSWORD);

		assertThat(result.ok()).isTrue();
		assertThat(mongo.getCollection(Collections.USERS).distinct("role", String.class).into(new java.util.ArrayList<>()))
			.containsExactlyInAnyOrder("CLIENT", "ARTISAN", "GUIDE", "DMC");
		assertThat(count(Collections.SUPPORT_AGENTS)).isZero();
		// The small catalogue, then the preview's own (PreviewCatalogueSeed).
		assertThat(count(Collections.LANDMARKS)).isEqualTo(10 + 152);
		assertThat(count(Collections.GUIDES)).isEqualTo(2 + 16);
		assertThat(count(Collections.EXPERIENCES)).isEqualTo(4 + 29);
		assertThat(count(Collections.ARTISANS)).isEqualTo(3 + 10);
		assertThat(count(Collections.PRODUCTS)).isEqualTo(6 + 16);
		assertThat(count(Collections.AVAILABILITY_RULES)).isEqualTo(7 + 16 + 29);
	}

	/** A preview seeded with the old entry fees gets the ministry's; a fee typed by staff since then stays. */
	@Test
	void aPreviewsOldEntryFeesAreCorrectedOnce() {
		SeedRunner preview = new SeedRunner(sets, mongo, new AppProperties("preview"));
		assertThat(preview.run(false, true, PASSWORD).ok()).isTrue();
		var landmarks = mongo.getCollection(Collections.LANDMARKS);
		Document volubilis = new Document("name", "Site archéologique de Volubilis");
		Document caves = new Document("name", "Grottes d'Hercule");
		landmarks.updateOne(volubilis, new Document("$set", new Document("entryFee", 7_000L)));
		landmarks.updateOne(caves, new Document("$set", new Document("entryFee", 9_000L)));

		assertThat(preview.run(false, true, PASSWORD).ok()).isTrue();

		assertThat(landmarks.find(volubilis).first()).containsEntry("entryFee", 10_000L);
		assertThat(landmarks.find(caves).first()).containsEntry("entryFee", 9_000L);
	}

	/** What the guides and artisans of a preview see, read back through the services their dashboard calls. */
	@Test
	void aPreviewsPartnersHaveBookingsOrdersEarningsAndReviews() {
		SeedRunner preview = new SeedRunner(sets, mongo, new AppProperties("preview"));
		assertThat(preview.run(false, true, PASSWORD).ok()).isTrue();
		String guide1 = SeedIds.of(SeedIds.USERS, 9).toHexString();
		String artisan1 = SeedIds.of(SeedIds.USERS, 6).toHexString();
		PageRequest all = PageRequest.of(0, 50);

		List<Reservation> bookings = reservations.providerPage(ProviderType.GUIDE, guide1, ReservationService.Filter.none(), all).getContent();
		assertThat(bookings).hasSize(10).allSatisfy(r -> {
			assertThat(r.getVersion()).isNotNull();
			assertThat(r.getSnapshot().title()).isNotBlank();
			assertThat(r.getStartAt()).isBefore(r.getEndAt());
			assertThat(r.getCreatedAt()).isBefore(r.getStartAt());
		});
		assertThat(bookings).filteredOn(r -> r.getStatus() == ReservationStatus.AWAITING_CONFIRMATION).hasSize(2);
		assertThat(reservations.providerPage(ProviderType.ARTISAN, artisan1, ReservationService.Filter.none(), all).getContent()).hasSize(4);

		assertThat(orders.artisanPage(artisan1, null, all).getContent()).hasSize(8)
			.allSatisfy(o -> assertThat(o.getTotal()).isEqualTo(o.getItemsSubtotal() + o.getShippingFee()));

		// Each partner with an offer has the same rating: invented reviews rank nobody.
		assertThat(mongo.getCollection(Collections.GUIDES).distinct("ratingAverage", Double.class)
			.into(new java.util.ArrayList<>())).containsExactly(4.7);
		Document profile = mongo.getCollection(Collections.ARTISANS)
			.find(new Document("_id", SeedIds.of(SeedIds.ARTISANS, 1))).first();
		assertThat(profile.getInteger("ratingCount")).isEqualTo(3);

		// Every seeded partner is on the map; a point moved in the dashboard is not put back.
		assertThat(artisans.requireOwn(artisan1).getVisitPoint().directions()).isNotBlank();
		assertThat(guides.requireOwn(guide1).getVisitPoint().shownAt()).isNotNull();
		for (String partners : List.of(Collections.GUIDES, Collections.ARTISANS)) {
			assertThat(mongo.getCollection(partners).countDocuments(new Document("visitPoint", null))).isZero();
		}
		artisans.updateVisitPoint(artisan1, new VisitPointRequest(32.3, -9.23, "Moved", null, false));

		// The payout is exactly its earnings, and those point back at it.
		for (Payout p : mongo.findAll(Payout.class)) {
			List<Earning> paid = mongo.findAll(Earning.class).stream().filter(e -> p.getId().equals(e.getPayoutId())).toList();
			assertThat(paid).isNotEmpty().allSatisfy(e -> assertThat(e.getStatus()).isEqualTo(EarningStatus.PAID));
			assertThat(paid).extracting(Earning::getId).containsExactlyInAnyOrderElementsOf(p.getEarningIds());
			assertThat(paid.stream().mapToLong(Earning::getNet).sum()).isEqualTo(p.getAmount());
		}
		assertThat(count(Collections.PAYOUTS)).isEqualTo(2);

		// The hourly job finds every earning already there, and a second seed changes nothing.
		long earnings = count(Collections.EARNINGS);
		assertThat(earningService.catchUp(Instant.now())).isZero();
		assertThat(count(Collections.EARNINGS)).isEqualTo(earnings);
		assertThat(preview.run(false, true, PASSWORD).sets()).allSatisfy(r -> assertThat(r.inserted()).as(r.id()).isZero());
		assertThat(artisans.requireOwn(artisan1).getVisitPoint().directions()).isEqualTo("Moved");
	}

	@Test
	void refusesWithoutAStrongEnoughPassword() {
		assertThat(runner.run(false, null).refusal()).contains("SEED_PASSWORD");
		assertThat(runner.run(false, "short").refusal()).contains("at least 12");
		assertThat(count(Collections.USERS)).isZero();
	}
}
