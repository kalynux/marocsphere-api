package ma.marocsphere.core.database.migrations;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.database.Migration;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.IndexDefinition;
import org.springframework.stereotype.Component;

/**
 * Stripe webhooks, earnings and payouts (3.12, ADR-002 D-7, D-8, D-67).
 *
 * <ul>
 *   <li>{@code payment_webhook_events}: the id is Stripe's event id (unique by itself); a TTL
 *       index deletes an event 45 days after it arrived (Stripe retries for 3 days at most);</li>
 *   <li>{@code earnings}: one per source (booking, or refund total for an adjustment); listed per
 *       beneficiary; released by the hourly job on {@code status} + {@code holdUntil}; taken by
 *       payouts on {@code payoutId};</li>
 *   <li>{@code payouts}: unique reference; listed per beneficiary and per status;</li>
 *   <li>{@code payout_accounts}: one per artisan or guide; found by account when it closes;</li>
 *   <li>{@code payments}: the back office lists them newest first, by status.</li>
 * </ul>
 */
@Component
public class M0013PaymentsEarningsPayouts implements Migration {

	@Override
	public String id() {
		return "0013-payments-earnings-payouts";
	}

	@Override
	public String description() {
		return "webhook events, earnings, payouts and payout accounts have no indexes; payments cannot be listed by date";
	}

	@Override
	public void apply(Context ctx) {
		Map<String, List<IndexDefinition>> indexes = new LinkedHashMap<>();
		indexes.put(Collections.PAYMENT_WEBHOOK_EVENTS, List.of(
				new Index().on("receivedAt", Sort.Direction.ASC).expire(Duration.ofDays(45)).named("receivedAt_ttl")));
		indexes.put(Collections.EARNINGS, List.of(
				new Index().on("source.type", Sort.Direction.ASC).on("source.id", Sort.Direction.ASC).unique()
					.named("source_unique"),
				new Index().on("beneficiaryType", Sort.Direction.ASC).on("beneficiaryId", Sort.Direction.ASC)
					.on("status", Sort.Direction.ASC).on("createdAt", Sort.Direction.DESC).named("beneficiary"),
				new Index().on("status", Sort.Direction.ASC).on("holdUntil", Sort.Direction.ASC).named("release"),
				new Index().on("payoutId", Sort.Direction.ASC).sparse().named("payout"),
				new Index().on("reservationId", Sort.Direction.ASC).named("reservation"),
				new Index().on("createdAt", Sort.Direction.DESC).named("createdAt")));
		indexes.put(Collections.PAYOUTS, List.of(
				new Index().on("reference", Sort.Direction.ASC).unique().named("reference_unique"),
				new Index().on("beneficiaryType", Sort.Direction.ASC).on("beneficiaryId", Sort.Direction.ASC)
					.on("createdAt", Sort.Direction.DESC).named("beneficiary"),
				new Index().on("status", Sort.Direction.ASC).on("createdAt", Sort.Direction.DESC).named("status"),
				new Index().on("createdAt", Sort.Direction.DESC).named("createdAt")));
		indexes.put(Collections.PAYOUT_ACCOUNTS, List.of(
				new Index().on("beneficiaryType", Sort.Direction.ASC).on("beneficiaryId", Sort.Direction.ASC).unique()
					.named("beneficiary_unique"),
				new Index().on("userId", Sort.Direction.ASC).named("user")));
		indexes.put(Collections.PAYMENTS, List.of(
				new Index().on("status", Sort.Direction.ASC).on("createdAt", Sort.Direction.DESC).named("status"),
				new Index().on("createdAt", Sort.Direction.DESC).named("createdAt")));
		indexes.forEach((collection, list) -> {
			for (IndexDefinition index : list) {
				if (ctx.dryRun()) {
					ctx.log().info("would create {} {} on {}", index.getIndexKeys(), index.getIndexOptions(), collection);
					continue;
				}
				ctx.mongo().indexOps(collection).createIndex(index);
			}
		});
	}
}
