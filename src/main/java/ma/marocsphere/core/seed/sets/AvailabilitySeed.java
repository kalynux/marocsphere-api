package ma.marocsphere.core.seed.sets;

import java.util.ArrayList;
import java.util.List;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.seed.SeedContext;
import ma.marocsphere.core.seed.SeedIds;
import ma.marocsphere.core.seed.SeedSet;
import ma.marocsphere.modules.bookings.models.OfferingType;
import ma.marocsphere.modules.bookings.models.ProviderType;
import org.bson.Document;
import org.springframework.stereotype.Component;

/**
 * Weekly availability of the seeded offerings (3.5), so slots can be listed and booked at once.
 * Days are 0 = Sunday … 6 = Saturday. No bookings are seeded: they depend on today's date.
 *
 * <pre>
 *   1 workshop, product 1 (tajine, 2 h)     Mon–Sat 09:00–13:00, 15:00–17:00
 *   2 workshop, product 5 (rug, 3 h)        Tue, Thu, Sat 09:00–12:00
 *   3 experience 1 (médina, 3 h)            every day 09:00–12:00, 14:00–17:00
 *   4 experience 2 (cooking, 4 h)           Mon, Wed, Fri, Sat 10:00–14:00
 *   5 experience 3 (Fès el-Bali, 3 h 30)    Tue–Sun 09:00–12:30
 *   6 guide 1's private tour (Marrakech)    Mon–Fri 08:00–18:00   ← overlaps experiences 1 and 2
 *   7 guide 2's private tour (Fès)          Sat, Sun 08:00–18:00, Mon 14:00–18:00
 * </pre>
 *
 * Guide 1 offers experiences 1, 2 and a private tour at the same hours: booking one closes the
 * others at that time (D-54).
 */
@Component
public class AvailabilitySeed implements SeedSet {

	@Override
	public String id() {
		return "06-availability";
	}

	@Override
	public void apply(SeedContext ctx) {
		rule(ctx, 1, OfferingType.WORKSHOP, SeedIds.PRODUCTS, 1, SeedIds.ARTISANS, 1,
				windows(List.of(1, 2, 3, 4, 5, 6), "09:00", "13:00", "15:00", "17:00"));
		rule(ctx, 2, OfferingType.WORKSHOP, SeedIds.PRODUCTS, 5, SeedIds.ARTISANS, 3,
				windows(List.of(2, 4, 6), "09:00", "12:00"));
		rule(ctx, 3, OfferingType.EXPERIENCE, SeedIds.EXPERIENCES, 1, SeedIds.GUIDES, 1,
				windows(List.of(0, 1, 2, 3, 4, 5, 6), "09:00", "12:00", "14:00", "17:00"));
		rule(ctx, 4, OfferingType.EXPERIENCE, SeedIds.EXPERIENCES, 2, SeedIds.GUIDES, 1,
				windows(List.of(1, 3, 5, 6), "10:00", "14:00"));
		rule(ctx, 5, OfferingType.EXPERIENCE, SeedIds.EXPERIENCES, 3, SeedIds.GUIDES, 2,
				windows(List.of(0, 2, 3, 4, 5, 6), "09:00", "12:30"));
		rule(ctx, 6, OfferingType.GUIDE, SeedIds.GUIDES, 1, SeedIds.GUIDES, 1,
				windows(List.of(1, 2, 3, 4, 5), "08:00", "18:00"));
		List<Document> guide2 = new ArrayList<>(windows(List.of(0, 6), "08:00", "18:00"));
		guide2.addAll(windows(List.of(1), "14:00", "18:00"));
		rule(ctx, 7, OfferingType.GUIDE, SeedIds.GUIDES, 2, SeedIds.GUIDES, 2, guide2);
	}

	private static void rule(SeedContext ctx, int n, OfferingType type, int offeringGroup, int offering,
			int providerGroup, int provider, List<Document> weekly) {
		ctx.insertIfAbsent(Collections.AVAILABILITY_RULES, new Document("_id", SeedIds.of(SeedIds.AVAILABILITY_RULES, n))
			.append("version", 0L)
			.append("offeringType", type.name())
			.append("offeringId", SeedIds.of(offeringGroup, offering))
			.append("providerType", (providerGroup == SeedIds.ARTISANS ? ProviderType.ARTISAN : ProviderType.GUIDE).name())
			.append("providerId", SeedIds.of(providerGroup, provider))
			.append("timezone", "Africa/Casablanca")
			.append("weekly", weekly)
			.append("blockedDates", List.of()));
	}

	/** The same windows ({@code start, end, start, end…}) on each of {@code days}. */
	private static List<Document> windows(List<Integer> days, String... times) {
		List<Document> list = new ArrayList<>();
		for (int day : days) {
			for (int i = 0; i < times.length; i += 2) {
				list.add(new Document("dayOfWeek", day).append("start", times[i]).append("end", times[i + 1]));
			}
		}
		return list;
	}
}
