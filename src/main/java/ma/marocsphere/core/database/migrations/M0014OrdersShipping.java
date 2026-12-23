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
 * Checkout, orders and shipping (3.13, ADR-002 D-4, D-5, D-6, D-68).
 *
 * <ul>
 *   <li>{@code orders}: unique reference; listed per client and per artisan, newest first; found
 *       per checkout (its payment's {@code purposeId}); the jobs find unpaid ones by
 *       {@code paymentDueBy} and unshipped ones by {@code shipBy};</li>
 *   <li>{@code checkout_quotes}: a TTL index deletes a quote a day after it expired;</li>
 *   <li>{@code shipments}: one per order; a tracking number once per carrier; the tracking job
 *       takes the moving ones least recently asked first;</li>
 *   <li>{@code shipping_labels}: one per shipment; deleted at {@code expiresAt} (TTL);</li>
 *   <li>{@code earnings}: found per order.</li>
 * </ul>
 */
@Component
public class M0014OrdersShipping implements Migration {

	@Override
	public String id() {
		return "0014-orders-shipping";
	}

	@Override
	public String description() {
		return "orders, checkout quotes, shipments and shipping labels have no indexes";
	}

	@Override
	public void apply(Context ctx) {
		Map<String, List<IndexDefinition>> indexes = new LinkedHashMap<>();
		indexes.put(Collections.ORDERS, List.of(
				new Index().on("reference", Sort.Direction.ASC).unique().named("reference_unique"),
				new Index().on("checkoutId", Sort.Direction.ASC).on("createdAt", Sort.Direction.ASC).named("checkout"),
				new Index().on("clientId", Sort.Direction.ASC).on("createdAt", Sort.Direction.DESC).named("client"),
				new Index().on("artisanId", Sort.Direction.ASC).on("status", Sort.Direction.ASC)
					.on("createdAt", Sort.Direction.DESC).named("artisan"),
				new Index().on("status", Sort.Direction.ASC).on("paymentDueBy", Sort.Direction.ASC).named("unpaid"),
				new Index().on("status", Sort.Direction.ASC).on("shipBy", Sort.Direction.ASC).named("unshipped"),
				new Index().on("status", Sort.Direction.ASC).on("deliveredAt", Sort.Direction.ASC).named("delivered"),
				new Index().on("clientUserId", Sort.Direction.ASC).named("clientUser"),
				new Index().on("createdAt", Sort.Direction.DESC).named("createdAt")));
		indexes.put(Collections.CHECKOUT_QUOTES, List.of(
				new Index().on("expiresAt", Sort.Direction.ASC).expire(Duration.ofDays(1)).named("expiresAt_ttl")));
		indexes.put(Collections.SHIPMENTS, List.of(
				new Index().on("orderId", Sort.Direction.ASC).unique().named("order_unique"),
				new Index().on("carrier", Sort.Direction.ASC).on("trackingNumber", Sort.Direction.ASC).unique()
					.named("tracking_unique"),
				new Index().on("status", Sort.Direction.ASC).on("lastPolledAt", Sort.Direction.ASC).named("tracking"),
				new Index().on("createdAt", Sort.Direction.DESC).named("createdAt")));
		indexes.put(Collections.SHIPPING_LABELS, List.of(
				new Index().on("shipmentId", Sort.Direction.ASC).unique().named("shipment_unique"),
				new Index().on("expiresAt", Sort.Direction.ASC).expire(Duration.ZERO).named("expiresAt_ttl")));
		indexes.put(Collections.EARNINGS, List.of(
				new Index().on("orderId", Sort.Direction.ASC).sparse().named("order")));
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
