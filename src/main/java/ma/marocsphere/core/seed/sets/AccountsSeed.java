package ma.marocsphere.core.seed.sets;

import java.util.Date;
import java.util.List;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.seed.SeedContext;
import ma.marocsphere.core.seed.SeedIds;
import ma.marocsphere.core.seed.SeedSet;
import ma.marocsphere.core.text.NameKey;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.stereotype.Component;

/**
 * At least one account per role, each with its profile (ADR-001 D-2, ADR-002 addresses and
 * private tour). Every account logs in with {@code SEED_PASSWORD}. Emails use the reserved
 * {@code .test} domain, so nothing can ever be mailed to them. People are fictional.
 *
 * <pre>
 *   developer@marocsphere.test   DEVELOPER    client1@…  CLIENT   artisan1@…  ARTISAN (cooperative)
 *   superadmin@marocsphere.test  SUPER_ADMIN  client2@…  CLIENT   artisan2@…  ARTISAN (independent)
 *   admin@marocsphere.test       ADMIN        guide1@…   GUIDE    artisan3@…  ARTISAN (cooperative)
 *   data@marocsphere.test        ADMIN_DATA   guide2@…   GUIDE
 *   support@marocsphere.test     SUPPORT      dmc@…      DMC
 * </pre>
 */
@Component
public class AccountsSeed implements SeedSet {

	@Override
	public String id() {
		return "02-accounts";
	}

	@Override
	public void apply(SeedContext ctx) {
		if (ctx.staff()) {
			staff(ctx);
		}

		// ── Clients, each with a delivery address ──
		user(ctx, 4, "client1@marocsphere.test", Role.CLIENT, "Sophie", "Martin", "fr", "FR");
		client(ctx, 1, 4, address("5eed0002000000000000a001", "Sophie Martin", "+33 6 00 00 00 01",
				"12 rue des Lilas", "Paris", "75011", "FR"));
		user(ctx, 5, "client2@marocsphere.test", Role.CLIENT, "John", "Smith", "en", "GB");
		client(ctx, 2, 5, address("5eed0002000000000000a002", "John Smith", "+44 7700 000002",
				"8 Baker Lane", "London", "NW1 6XE", "GB"));

		// ── Artisans: two in a cooperative, one independent. Pick-up addresses for DHL (ADR-002 D-5) ──
		user(ctx, 6, "artisan1@marocsphere.test", Role.ARTISAN, "Fatima", "Zahra", "fr", null);
		artisan(ctx, 1, 6, "Poterie", "Potière depuis vingt ans, émaux traditionnels de Safi.", "Safi",
				CooperativesSeed.POTTERY_SAFI, true,
				pickup("Fatima Zahra", "+212 600 000 006", "Quartier des Potiers, Colline de Safi", "Safi", "46000"));
		user(ctx, 7, "artisan2@marocsphere.test", Role.ARTISAN, "Youssef", "Benali", "fr", null);
		artisan(ctx, 2, 7, "Maroquinerie", "Sacs et babouches en cuir tanné à Chouara.", "Fès", null, true,
				pickup("Youssef Benali", "+212 600 000 007", "Derb Chouara, Fès el-Bali", "Fès", "30110"));
		user(ctx, 8, "artisan3@marocsphere.test", Role.ARTISAN, "Khadija", "Amrani", "ar", null);
		artisan(ctx, 3, 8, "Tissage", "Tapis tissés à la main, laine et teintures naturelles.", "Taznakht",
				CooperativesSeed.WEAVING_TAZNAKHT, false,
				pickup("Khadija Amrani", "+212 600 000 008", "Centre de Taznakht", "Taznakht", "45550"));

		// ── Guides, with the private-tour offering (ADR-002 D-1) ──
		user(ctx, 9, "guide1@marocsphere.test", Role.GUIDE, "Hassan", "Idrissi", "fr", null);
		guide(ctx, 1, 9, "Marrakech", "Guide officiel, médina et cuisine marocaine.",
				List.of("fr", "en", "ar"), List.of("Médina", "Gastronomie"), 12, "GT-MRK-0001", 25_000L);
		user(ctx, 10, "guide2@marocsphere.test", Role.GUIDE, "Leila", "Tazi", "fr", null);
		guide(ctx, 2, 10, "Fès", "Histoire de Fès, artisanat et souks.",
				List.of("fr", "es", "ar"), List.of("Histoire", "Artisanat"), 7, "GT-FES-0002", 20_000L);

		// ── DMC: admin CRUD only for now (D-18); its login is refused (D-36) ──
		user(ctx, 11, "dmc@marocsphere.test", Role.DMC, "Karim", "Alaoui", "fr", null);
		ctx.insertIfAbsent(Collections.DMCS, new Document("_id", SeedIds.of(SeedIds.DMCS, 1))
			.append("userId", userId(11))
			.append("companyName", "Atlas Journeys")
			.append("coverageArea", "Marrakech-Safi"));
	}

	/**
	 * Platform staff: `users` only, plus the support agent's profile. The staff levels (D-64):
	 * developer 0, super admin 1, admin 2, support 3; ADMIN_DATA reads only. Never on a server (D-89).
	 */
	private static void staff(SeedContext ctx) {
		user(ctx, 12, "developer@marocsphere.test", Role.DEVELOPER, "Driss", "Developer", "fr", null);
		user(ctx, 13, "superadmin@marocsphere.test", Role.SUPER_ADMIN, "Nadia", "Superadmin", "fr", null);
		user(ctx, 1, "admin@marocsphere.test", Role.ADMIN, "Amina", "Admin", "fr", null);
		user(ctx, 2, "data@marocsphere.test", Role.ADMIN_DATA, "Omar", "Data", "fr", null);
		user(ctx, 3, "support@marocsphere.test", Role.SUPPORT, "Salma", "Support", "fr", null);
		ctx.insertIfAbsent(Collections.SUPPORT_AGENTS, new Document("_id", SeedIds.of(SeedIds.SUPPORT_AGENTS, 1))
			.append("userId", userId(3))
			.append("specialty", "Comptes et paiements")
			.append("coverageArea", "Maroc"));
	}

	static ObjectId userId(int n) {
		return SeedIds.of(SeedIds.USERS, n);
	}

	private static void user(SeedContext ctx, int n, String email, Role role, String firstName, String lastName,
			String language, String nationality) {
		Document doc = new Document("_id", userId(n))
			.append("email", email)
			.append("emailVerifiedAt", new Date())
			.append("passwordHash", ctx.passwordHash())
			.append("role", role.name())
			.append("status", "ENABLED")
			.append("firstName", firstName)
			.append("lastName", lastName)
			.append("phone", null)
			.append("preferredLanguage", language)
			.append("nationality", nationality);
		ctx.insertIfAbsent(Collections.USERS, doc);
	}

	private static void client(SeedContext ctx, int n, int user, Document address) {
		ctx.insertIfAbsent(Collections.CLIENTS, new Document("_id", SeedIds.of(SeedIds.CLIENTS, n))
			.append("userId", userId(user))
			.append("addresses", List.of(address)));
	}

	private static void artisan(SeedContext ctx, int n, int user, String craft, String bio, String city,
			Integer cooperative, boolean exportEligible, Document pickupAddress) {
		ctx.insertIfAbsent(Collections.ARTISANS, new Document("_id", SeedIds.of(SeedIds.ARTISANS, n))
			.append("version", 0L)
			.append("userId", userId(user))
			.append("accountEnabled", true)
			.append("craftCategory", craft)
			.append("craftKey", NameKey.of(craft))
			.append("bio", bio)
			.append("city", city)
			.append("cityKey", NameKey.of(city))
			.append("cooperativeId", cooperative == null ? null : SeedIds.of(SeedIds.COOPERATIVES, cooperative))
			.append("independent", cooperative == null)
			.append("exportEligible", exportEligible)
			.append("dmcId", null)
			.append("pickupAddress", pickupAddress)
			.append("ratingAverage", 0.0)
			.append("ratingCount", 0));
	}

	private static void guide(SeedContext ctx, int n, int user, String city, String bio, List<String> languages,
			List<String> specialties, int years, String license, long pricePerHour) {
		ctx.insertIfAbsent(Collections.GUIDES, new Document("_id", SeedIds.of(SeedIds.GUIDES, n))
			.append("version", 0L)
			.append("userId", userId(user))
			.append("accountEnabled", true)
			.append("bio", bio)
			.append("city", city)
			.append("cityKey", NameKey.of(city))
			.append("languages", languages)
			.append("specialties", specialties)
			.append("yearsOfExperience", years)
			.append("licenseNumber", license)
			.append("certificationStatus", "CERTIFIED")
			.append("certificationScore", 4.5)
			.append("available", true)
			.append("dmcId", null)
			.append("privateTour", new Document("enabled", true)
				.append("pricePerHour", pricePerHour)
				.append("currency", "MAD")
				.append("minHours", 2)
				.append("maxHours", 8)
				.append("minNoticeHours", 24))
			.append("ratingAverage", 0.0)
			.append("ratingCount", 0));
	}

	private static Document address(String id, String fullName, String phone, String line1, String city,
			String postalCode, String country) {
		return new Document("id", new ObjectId(id))
			.append("fullName", fullName)
			.append("phone", phone)
			.append("line1", line1)
			.append("line2", null)
			.append("city", city)
			.append("postalCode", postalCode)
			.append("countryCode", country)
			.append("isDefault", true);
	}

	private static Document pickup(String fullName, String phone, String line1, String city, String postalCode) {
		return new Document("fullName", fullName)
			.append("phone", phone)
			.append("line1", line1)
			.append("line2", null)
			.append("city", city)
			.append("postalCode", postalCode)
			.append("countryCode", "MA");
	}
}
