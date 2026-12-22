package ma.marocsphere.core.database.migrations;

import java.util.List;
import java.util.Map;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.database.Migration;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.IndexDefinition;
import org.springframework.data.mongodb.core.index.PartialIndexFilter;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.stereotype.Component;

/**
 * Bookings and payments (3.5, ADR-002):
 * <ul>
 *   <li>{@code availability_rules}: one per offering (unique), and by provider.</li>
 *   <li>{@code reservations}: the reference (unique); the provider's time, read by every booking
 *       and slot list; the client's and the provider's lists; one index per job
 *       ({@code status} with the deadline it sweeps); the admin list by status.</li>
 *   <li>{@code payments}: the provider's intent id (unique), the client secret (the fake's
 *       confirm; partial: a provider may not keep one), and what each payment is for.</li>
 *   <li>{@code provider_locks} is created empty: a booking transaction writes it, and creating a
 *       collection inside many concurrent transactions would make them fail.</li>
 * </ul>
 */
@Component
public class M0006BookingIndexes implements Migration {

	@Override
	public String id() {
		return "0006-booking-indexes";
	}

	@Override
	public String description() {
		return "bookings and payments have no indexes, and provider_locks does not exist: booking fails or scans";
	}

	@Override
	public void apply(Context ctx) {
		Map<String, List<IndexDefinition>> indexes = Map.of(
				Collections.AVAILABILITY_RULES, List.of(
						new Index().on("offeringType", Sort.Direction.ASC).on("offeringId", Sort.Direction.ASC)
							.unique().named("offering_unique"),
						new Index().on("providerType", Sort.Direction.ASC).on("providerId", Sort.Direction.ASC)
							.named("provider")),
				Collections.RESERVATIONS, List.of(
						new Index().on("reference", Sort.Direction.ASC).unique().named("reference_unique"),
						new Index().on("providerType", Sort.Direction.ASC).on("providerId", Sort.Direction.ASC)
							.on("startAt", Sort.Direction.ASC).named("provider_time"),
						new Index().on("providerType", Sort.Direction.ASC).on("providerId", Sort.Direction.ASC)
							.on("createdAt", Sort.Direction.DESC).named("provider_own"),
						new Index().on("clientId", Sort.Direction.ASC).on("createdAt", Sort.Direction.DESC)
							.named("client_own"),
						new Index().on("status", Sort.Direction.ASC).on("paymentDueBy", Sort.Direction.ASC)
							.named("job_unpaid"),
						new Index().on("status", Sort.Direction.ASC).on("confirmBy", Sort.Direction.ASC)
							.named("job_unconfirmed"),
						new Index().on("status", Sort.Direction.ASC).on("endAt", Sort.Direction.ASC)
							.named("job_complete"),
						new Index().on("status", Sort.Direction.ASC).on("createdAt", Sort.Direction.DESC)
							.named("admin_status")),
				Collections.PAYMENTS, List.of(
						new Index().on("providerIntentId", Sort.Direction.ASC).unique().named("intent_unique"),
						new Index().on("clientSecret", Sort.Direction.ASC)
							.partial(PartialIndexFilter.of(Criteria.where("clientSecret").exists(true)))
							.named("client_secret"),
						new Index().on("purpose", Sort.Direction.ASC).on("purposeId", Sort.Direction.ASC)
							.named("purpose")));
		for (String collection : List.of(Collections.AVAILABILITY_RULES, Collections.RESERVATIONS, Collections.PAYMENTS)) {
			for (IndexDefinition index : indexes.get(collection)) {
				if (ctx.dryRun()) {
					ctx.log().info("would create {} {} on {}", index.getIndexKeys(), index.getIndexOptions(), collection);
					continue;
				}
				ctx.mongo().indexOps(collection).createIndex(index);
			}
		}
		if (ctx.mongo().collectionExists(Collections.PROVIDER_LOCKS)) {
			return;
		}
		if (ctx.dryRun()) {
			ctx.log().info("would create the collection {}", Collections.PROVIDER_LOCKS);
			return;
		}
		ctx.mongo().createCollection(Collections.PROVIDER_LOCKS);
	}
}
