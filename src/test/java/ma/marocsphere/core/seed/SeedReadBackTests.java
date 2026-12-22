package ma.marocsphere.core.seed;

import static org.assertj.core.api.Assertions.assertThat;

import ma.marocsphere.TestcontainersConfiguration;
import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.database.MigrationRunner;
import ma.marocsphere.modules.artisans.models.Artisan;
import ma.marocsphere.modules.artisans.repositories.ArtisanRepository;
import ma.marocsphere.modules.auth.services.AuthService;
import ma.marocsphere.modules.clients.models.Client;
import ma.marocsphere.modules.clients.repositories.ClientRepository;
import ma.marocsphere.modules.cooperatives.repositories.CooperativeRepository;
import ma.marocsphere.modules.guides.models.CertificationStatus;
import ma.marocsphere.modules.guides.models.Guide;
import ma.marocsphere.modules.guides.repositories.GuideRepository;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.models.UserStatus;
import ma.marocsphere.modules.users.repositories.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;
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
	ArtisanRepository artisans;

	@Autowired
	GuideRepository guides;

	@Autowired
	CooperativeRepository cooperatives;

	@Autowired
	AuthService auth;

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
	void seededAccountsSignInWithTheSeedPassword() {
		AuthService.Session session = auth.login("artisan1@marocsphere.test", PASSWORD);
		assertThat(session.token()).isNotBlank();
		assertThat(session.body().user().role()).isEqualTo(Role.ARTISAN);
		assertThat(session.body().user().profileId()).isNotNull();
	}
}
