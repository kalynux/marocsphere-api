package ma.marocsphere.core.seed;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import ma.marocsphere.TestcontainersConfiguration;
import ma.marocsphere.config.AppProperties;
import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.common.CustomsData;
import ma.marocsphere.core.database.MigrationRunner;
import ma.marocsphere.modules.artisans.models.Artisan;
import ma.marocsphere.modules.artisans.repositories.ArtisanRepository;
import ma.marocsphere.modules.assistant.models.AssistantConversation;
import ma.marocsphere.modules.assistant.models.AssistantMessage;
import ma.marocsphere.modules.assistant.models.MessageRole;
import ma.marocsphere.modules.assistant.services.AssistantService;
import ma.marocsphere.modules.auth.services.AuthService;
import ma.marocsphere.modules.bookings.dto.BookingDtos;
import ma.marocsphere.modules.bookings.models.AvailabilityRule;
import ma.marocsphere.modules.bookings.models.ProviderType;
import ma.marocsphere.modules.bookings.repositories.AvailabilityRuleRepository;
import ma.marocsphere.modules.bookings.services.BookingService;
import ma.marocsphere.modules.cart.dto.CartDtos;
import ma.marocsphere.modules.cart.services.CartService;
import ma.marocsphere.modules.catalog.models.Product;
import ma.marocsphere.modules.catalog.models.ProductCategory;
import ma.marocsphere.modules.catalog.repositories.ProductRepository;
import ma.marocsphere.modules.catalog.sustainability.Sustainability;
import ma.marocsphere.modules.clients.models.Client;
import ma.marocsphere.modules.clients.repositories.ClientRepository;
import ma.marocsphere.modules.cooperatives.repositories.CooperativeRepository;
import ma.marocsphere.modules.experiences.models.Experience;
import ma.marocsphere.modules.experiences.models.ExperienceCategory;
import ma.marocsphere.modules.experiences.repositories.ExperienceRepository;
import ma.marocsphere.modules.favorites.dto.FavoriteDtos;
import ma.marocsphere.modules.favorites.services.FavoriteService;
import ma.marocsphere.modules.guides.models.CertificationStatus;
import ma.marocsphere.modules.guides.models.Guide;
import ma.marocsphere.modules.guides.repositories.GuideRepository;
import ma.marocsphere.modules.itineraries.dto.ItineraryDtos;
import ma.marocsphere.modules.itineraries.models.Itinerary;
import ma.marocsphere.modules.itineraries.models.StopKind;
import ma.marocsphere.modules.itineraries.services.ItineraryService;
import ma.marocsphere.modules.landmarks.models.Landmark;
import ma.marocsphere.modules.landmarks.models.PriceCategory;
import ma.marocsphere.modules.landmarks.repositories.LandmarkRepository;
import ma.marocsphere.modules.landmarks.services.LandmarkService;
import ma.marocsphere.modules.messaging.models.Conversation;
import ma.marocsphere.modules.messaging.models.Message;
import ma.marocsphere.modules.messaging.models.Side;
import ma.marocsphere.modules.messaging.services.DirectConversationService;
import ma.marocsphere.modules.messaging.services.MessageService;
import ma.marocsphere.modules.messaging.services.SupportConversationService;
import ma.marocsphere.modules.payouts.models.PayoutAccount;
import ma.marocsphere.modules.payouts.models.Rib;
import ma.marocsphere.modules.payouts.services.PayoutAccountService;
import ma.marocsphere.modules.payouts.services.PayoutRibs;
import ma.marocsphere.modules.reviews.dto.PlatformReviewDtos;
import ma.marocsphere.modules.community.dto.CommunityDtos;
import ma.marocsphere.modules.community.models.PostLike;
import ma.marocsphere.modules.community.services.InterestGroupService;
import ma.marocsphere.modules.community.services.PostService;
import ma.marocsphere.modules.community.services.PostViewer;
import ma.marocsphere.modules.reviews.models.PlatformReview;
import ma.marocsphere.modules.reviews.services.PlatformReviewService;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.models.UserStatus;
import ma.marocsphere.modules.users.repositories.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.test.context.ActiveProfiles;

/**
 * D-47's promise: the seed is written as raw documents, so the models must read it back as
 * they read their own writes. Checked here through the real repositories and login.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class SeedReadBackTests {

	static final String PASSWORD = "seed-password-for-tests";

	@Autowired
	MongoTemplate mongo;

	@Autowired
	MigrationRunner migrations;

	@Autowired
	SeedRunner seed;

	@Autowired
	UserRepository users;

	@Autowired
	ClientRepository clients;

	@Autowired
	LandmarkService landmarkService;

	@Autowired
	LandmarkRepository landmarkRepository;

	@Autowired
	ItineraryService itineraries;

	@Autowired
	AssistantService assistant;

	@Autowired
	ArtisanRepository artisans;

	@Autowired
	GuideRepository guides;

	@Autowired
	CooperativeRepository cooperatives;

	@Autowired
	ProductRepository products;

	@Autowired
	ExperienceRepository experiences;

	@Autowired
	AuthService auth;

	@Autowired
	AvailabilityRuleRepository availability;

	@Autowired
	BookingService bookings;

	@Autowired
	PlatformReviewService platformReviews;

	@Autowired
	FavoriteService favorites;

	@Autowired
	DirectConversationService conversations;

	@Autowired
	SupportConversationService support;

	@Autowired
	MessageService messages;

	@Autowired
	CartService carts;

	@Autowired
	PayoutAccountService payoutAccounts;

	@Autowired
	PayoutRibs ribs;

	@BeforeEach
	void seeded() {
		mongo.getDb().drop();
		assertThat(migrations.up(false).ok()).isTrue();
		assertThat(seed.run(false, PASSWORD).ok()).isTrue();
	}

	@Test
	void accountsAndProfilesReadBackThroughTheModels() {
		User client = users.findByEmail("client1@marocsphere.test").orElseThrow();
		assertThat(client.getRole()).isEqualTo(Role.CLIENT);
		assertThat(client.getStatus()).isEqualTo(UserStatus.ENABLED);
		assertThat(client.getCreatedAt()).isNotNull();
		Client clientProfile = clients.findByUserId(client.getId()).orElseThrow();
		assertThat(clientProfile.getAddresses()).singleElement().satisfies(a -> {
			assertThat(a.id()).isNotBlank();
			assertThat(a.countryCode()).isEqualTo("FR");
			assertThat(a.isDefault()).isTrue();
		});

		User artisan = users.findByEmail("artisan1@marocsphere.test").orElseThrow();
		Artisan artisanProfile = artisans.findByUserId(artisan.getId()).orElseThrow();
		assertThat(artisanProfile.isIndependent()).isFalse();
		assertThat(cooperatives.findById(artisanProfile.getCooperativeId())).isPresent();
		assertThat(artisanProfile.getPickupAddress().countryCode()).isEqualTo("MA");

		User guide = users.findByEmail("guide1@marocsphere.test").orElseThrow();
		Guide guideProfile = guides.findByUserId(guide.getId()).orElseThrow();
		assertThat(guideProfile.getCertificationStatus()).isEqualTo(CertificationStatus.CERTIFIED);
		assertThat(guideProfile.getPrivateTour().pricePerHour()).isEqualTo(25_000L);
		assertThat(guideProfile.getPrivateTour().currency()).isEqualTo("MAD");
	}

	@Test
	void productsReadBackThroughTheModelAndArePublic() {
		List<Product> all = products.findAll();
		assertThat(all).hasSize(6);
		assertThat(all.stream().filter(Product::isPublic)).hasSize(5);
		assertThat(all).filteredOn(p -> p.isSaleEnabled() && artisans.findById(p.getArtisanId()).orElseThrow().isExportEligible())
			.as("their artisans ship abroad")
			.hasSize(4)
			.allMatch(p -> CustomsData.isComplete(p.getSale().customs()));
		Product rug = all.stream().filter(p -> p.getName().startsWith("Tapis")).findFirst().orElseThrow();
		assertThat(rug.getCategory()).isEqualTo(ProductCategory.CARPETS_RUGS);
		assertThat(rug.isSaleEnabled()).isTrue();
		assertThat(rug.getWorkshop().meetingAddress().countryCode()).isEqualTo("MA");
		assertThat(rug.getSustainability().computed().badge()).isEqualTo(Sustainability.Badge.MASTER_ARTISAN);
		assertThat(rug.getVersion()).isNotNull();
		Artisan owner = artisans.findById(rug.getArtisanId()).orElseThrow();
		assertThat(owner.getCity()).isEqualTo("Taznakht");
	}

	@Test
	void experiencesReadBackThroughTheModelAndArePublic() {
		List<Experience> all = experiences.findAll();
		assertThat(all).hasSize(4);
		assertThat(all.stream().filter(Experience::isPublic)).hasSize(3);
		Experience fes = all.stream().filter(e -> e.getTitle().startsWith("Fès")).findFirst().orElseThrow();
		assertThat(fes.getCategory()).isEqualTo(ExperienceCategory.HISTORICAL);
		assertThat(fes.getCityKey()).isEqualTo("fes");
		assertThat(fes.getProgram()).contains("\n");
		assertThat(fes.getVersion()).isNotNull();
		Guide owner = guides.findById(fes.getGuideId()).orElseThrow();
		assertThat(owner.isListed()).isTrue();
		assertThat(all.stream().filter(e -> !e.isPublished()).findFirst().orElseThrow().getPricePerPerson()).isNull();
	}

	@Test
	void everySeededRuleOpensSlotsOnABookableOffering() {
		List<AvailabilityRule> rules = availability.findAll();
		assertThat(rules).hasSize(7);
		for (AvailabilityRule rule : rules) {
			assertThat(rule.getVersion()).isNotNull();
			BookingDtos.SlotsView view = bookings.slots(rule.getOfferingType(), rule.getOfferingId(), null, null);
			assertThat(view.slots().size() + view.ranges().size()).as(rule.getOfferingType() + " " + rule.getOfferingId())
				.isPositive();
		}
	}

	@Test
	void feedbackReadsBackThroughTheServices() {
		Page<PlatformReview> approved = platformReviews.approved(PageRequest.of(0, 10));
		assertThat(approved.getTotalElements()).isEqualTo(2);
		assertThat(platformReviews.publics(approved.getContent())).extracting(PlatformReviewDtos.PublicView::authorName)
			.containsExactlyInAnyOrder("Sophie M.", "Fatima Z.");

		String client1 = users.findByEmail("client1@marocsphere.test").orElseThrow().getId();
		Page<FavoriteDtos.FavoriteView> page = favorites.page(client1, null, PageRequest.of(0, 10));
		assertThat(page.getContent()).hasSize(4).allSatisfy(f -> {
			assertThat(f.available()).as(f.itemType() + " " + f.itemId()).isTrue();
			assertThat(f.item()).isNotNull();
		});
	}

	@Test
	void conversationsReadBackThroughTheServices() {
		String client1 = users.findByEmail("client1@marocsphere.test").orElseThrow().getId();
		String guide1 = users.findByEmail("guide1@marocsphere.test").orElseThrow().getId();
		String agent = users.findByEmail("support@marocsphere.test").orElseThrow().getId();

		Conversation direct = conversations.clientPage(client1, PageRequest.of(0, 10)).getContent().getFirst();
		assertThat(direct.unreadOf(Side.CLIENT)).isZero();
		assertThat(conversations.providerPage(ProviderType.GUIDE, guide1, PageRequest.of(0, 10)).getContent())
			.singleElement()
			.satisfies(c -> assertThat(c.unreadOf(Side.PROVIDER)).isEqualTo(1));
		assertThat(messages.page(direct, null, null, null)).extracting(Message::getSenderSide)
			.containsExactly(Side.CLIENT, Side.PROVIDER, Side.CLIENT);

		assertThat(support.inbox(agent, SupportConversationService.View.QUEUE, PageRequest.of(0, 10)).getContent())
			.singleElement()
			.satisfies(c -> assertThat(c.isOpen()).isTrue());
	}

	@Test
	void landmarksAndItinerariesReadBackThroughTheServices() {
		LandmarkService.Filter all = new LandmarkService.Filter(null, null, null, null, null, 10);
		assertThat(landmarkService.page(new LandmarkService.Filter("koutoubia", null, null, null, null, 10),
				PageRequest.of(0, 10), true).getContent()).extracting(Landmark::getName).containsExactly("Mosquée Koutoubia");
		assertThat(landmarkService.page(new LandmarkService.Filter(null, null, "FES", null, null, 10),
				PageRequest.of(0, 10), false).getContent()).extracting(Landmark::getName)
			.containsExactly("Université Al Quaraouiyine");
		// Within 5 km of Jemaa el-Fna: the four Marrakech landmarks.
		assertThat(landmarkService.pins(new LandmarkService.Filter(null, null, null, null,
				new double[] { 31.6258, -7.9891 }, 5))).hasSize(4);
		assertThat(landmarkService.pins(all)).hasSize(10);
		Landmark majorelle = landmarkService.require(SeedIds.of(SeedIds.LANDMARKS, 4).toHexString());
		assertThat(majorelle.getPriceCategory()).isEqualTo(PriceCategory.MEDIUM);
		assertThat(landmarkRepository.save(majorelle).getVersion()).isEqualTo(1L);

		String client1 = users.findByEmail("client1@marocsphere.test").orElseThrow().getId();
		Itinerary trip = itineraries.page(client1, PageRequest.of(0, 10)).getContent().getFirst();
		ItineraryDtos.ItineraryView view = itineraries.view(trip);
		assertThat(view.days()).hasSize(4);
		assertThat(view.days()).flatExtracting(ItineraryDtos.DayView::stops)
			.allSatisfy(s -> assertThat(s.available()).isTrue())
			.extracting(ItineraryDtos.StopView::kind)
			.contains(StopKind.LANDMARK, StopKind.EXPERIENCE, StopKind.ARTISAN, StopKind.GUIDE, StopKind.NOTE);
	}

	@Test
	void theAssistantConversationReadsBackAndItsDraftSaves() {
		String client1 = users.findByEmail("client1@marocsphere.test").orElseThrow().getId();
		AssistantConversation c = assistant.page(client1, PageRequest.of(0, 10)).getContent().getFirst();
		assertThat(c.getTitle()).isEqualTo("Deux jours à Marrakech");
		List<AssistantMessage> history = assistant.messages(c, null, null, null);
		assertThat(history).extracting(AssistantMessage::getRole).containsExactly(MessageRole.USER,
				MessageRole.ASSISTANT, MessageRole.USER, MessageRole.ASSISTANT);
		AssistantMessage draft = history.getLast();
		assertThat(draft.getItinerary().days()).hasSize(2);
		ItineraryDtos.ItineraryView trip = itineraries.view(assistant.saveItinerary(client1, draft.getId()));
		assertThat(trip.generatedByAi()).isTrue();
		assertThat(trip.days()).flatExtracting(ItineraryDtos.DayView::stops)
			.allSatisfy(s -> assertThat(s.available()).isTrue())
			.hasSize(4);
	}

	@Test
	void theCartReadsBackGroupedPerArtisan() {
		String client1 = users.findByEmail("client1@marocsphere.test").orElseThrow().getId();
		CartDtos.CartView cart = carts.view(client1);
		assertThat(cart.groups()).hasSize(2);
		assertThat(cart.groups().getFirst().lines()).extracting(CartDtos.Line::name).containsExactly("Tajine émaillé de Safi");
		assertThat(cart.groups().get(1).lines()).extracting(CartDtos.Line::status)
			.containsExactly(CartDtos.LineStatus.AVAILABLE, CartDtos.LineStatus.OUT_OF_STOCK);
		assertThat(cart.itemsSubtotal()).isEqualTo(2 * 35_000L + 120_000L);
		assertThat(cart.readyForCheckout()).isFalse();
		String client2 = users.findByEmail("client2@marocsphere.test").orElseThrow().getId();
		assertThat(carts.view(client2).lineCount()).isZero();
	}

	@Test
	void payoutAccountsReadBackForArtisan1AndGuide1Only() {
		PayoutAccount artisan1 = payoutAccounts.find(ProviderType.ARTISAN, SeedIds.of(SeedIds.ARTISANS, 1).toHexString())
			.orElseThrow();
		assertThat(ribs.read(artisan1.snapshot(), artisan1.getBeneficiaryType(), artisan1.getBeneficiaryId(), "seed"))
			.hasValueSatisfying(rib -> assertThat(Rib.hasRightKey(rib)).isTrue());
		assertThat(artisan1.getRibLast4()).isEqualTo("0170");
		assertThat(artisan1.getUserId()).isEqualTo(users.findByEmail("artisan1@marocsphere.test").orElseThrow().getId());
		assertThat(payoutAccounts.find(ProviderType.GUIDE, SeedIds.of(SeedIds.GUIDES, 1).toHexString())).isPresent();
		assertThat(payoutAccounts.find(ProviderType.ARTISAN, SeedIds.of(SeedIds.ARTISANS, 2).toHexString())).isEmpty();
	}

	/** The groups are the migration's; the likes are counted as they are stored. */
	@Test
	void theCommunityReadsBackThroughTheServices(@Autowired PostService posts, @Autowired PostViewer viewer,
			@Autowired InterestGroupService groups) {
		PostService.Filter everything = new PostService.Filter(null, null, null, false);
		List<CommunityDtos.PostView> feed = viewer.views(null, posts.feed(null, everything, PageRequest.of(0, 20)).getContent());
		assertThat(feed).hasSize(4);
		assertThat(feed).extracting(p -> p.author().name()).contains("Sophie M.", "John S.");
		assertThat(feed).filteredOn(p -> p.group() != null).extracting(p -> p.group().slug())
			.containsExactlyInAnyOrder("crafts", "food");
		assertThat(feed).flatExtracting(CommunityDtos.PostView::tags).as("every tag is on the site").hasSize(4);
		assertThat(feed).allSatisfy(p -> assertThat(mongo.count(
				Query.query(Criteria.where("postId").is(p.id())), PostLike.class)).isEqualTo(p.likeCount()));
		assertThat(groups.open(users.findByEmail("client1@marocsphere.test").orElseThrow().getId(), true))
			.extracting(CommunityDtos.GroupView::slug).containsExactly("hiking", "crafts");
	}

	@Test
	void seededProfilesCarryAVersionSoSavesUpdateThem() {
		assertThat(artisans.findAll()).allSatisfy(a -> assertThat(a.getVersion()).isEqualTo(0L));
		assertThat(guides.findAll()).allSatisfy(g -> assertThat(g.getVersion()).isEqualTo(0L));
		Artisan one = artisans.findAll().getFirst();
		assertThat(artisans.save(one).getVersion()).isEqualTo(1L);
		assertThat(artisans.count()).isEqualTo(3);
	}

	@Test
	void seededAccountsSignInWithTheSeedPassword() {
		AuthService.Session session = auth.login("artisan1@marocsphere.test", PASSWORD);
		assertThat(session.token()).isNotBlank();
		assertThat(session.body().user().role()).isEqualTo(Role.ARTISAN);
		assertThat(session.body().user().profileId()).isNotNull();
	}

	/** With the unique indexes of the migrations, and every document read by its model. */
	@Test
	void thePreviewCatalogueReadsBackToo(@Autowired List<SeedSet> sets) {
		assertThat(new SeedRunner(sets, mongo, new AppProperties("preview")).run(false, true, PASSWORD).ok()).isTrue();

		assertThat(landmarkRepository.findAll()).hasSize(162);
		assertThat(guides.findAll()).hasSize(18);
		assertThat(experiences.findAll()).hasSize(33);
		assertThat(artisans.findAll()).hasSize(13);
		assertThat(products.findAll()).hasSize(22);
		assertThat(products.findAll()).filteredOn(p -> p.getSale() != null && CustomsData.isComplete(p.getSale().customs()))
			.as("all but the two of the weaver who sells in Morocco only (D-97)")
			.hasSize(20);
		assertThat(availability.findAll()).hasSize(52);
	}
}
