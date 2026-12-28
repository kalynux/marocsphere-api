package ma.marocsphere.core.database.migrations;

import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Projections;
import com.mongodb.client.model.Sorts;
import com.mongodb.client.model.Updates;
import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.database.Migration;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.IndexDefinition;
import org.springframework.stereotype.Component;

/**
 * The money figures (launch plan P3.3, D-91):
 *
 * <ol>
 *   <li>Fills {@code capturedAt} on the payments charged before it existed: when the booking was confirmed, when the
 *       checkout's orders were paid, else at the first refund (a checkout paid too late is refunded at once), else when
 *       the payment was started. Only where it is missing, so a re-run changes
 *       nothing.</li>
 *   <li>Indexes what the figures read by date: the charges and the refunds of {@code payments}, the earnings paid.</li>
 * </ol>
 */
@Component
public class M0024MoneyFigures implements Migration {

	@Override
	public String id() {
		return "0024-money-figures";
	}

	@Override
	public String description() {
		return "the money figures leave out every payment charged before, and read whole collections";
	}

	@Override
	public void apply(Context ctx) {
		MongoCollection<Document> payments = ctx.mongo().getCollection(Collections.PAYMENTS);
		Bson undated = Filters.and(Filters.in("status", "CAPTURED", "PARTIALLY_REFUNDED", "REFUNDED"),
				Filters.eq("capturedAt", null));
		if (ctx.dryRun()) {
			ctx.log().info("would set capturedAt on {} payments", payments.countDocuments(undated));
		}
		else {
			for (Document p : payments.find(undated)
				.projection(Projections.include("purpose", "purposeId", "createdAt", "refunds.at"))
				.into(new ArrayList<>())) {
				Date at = "ORDER".equals(p.getString("purpose")) ? ordersPaid(ctx, p) : bookingConfirmed(ctx, p);
				payments.updateOne(Filters.and(Filters.eq("_id", p.get("_id")), undated),
						Updates.set("capturedAt", at == null ? firstRefundOrStart(p) : at));
			}
		}

		Map<String, List<IndexDefinition>> indexes = new LinkedHashMap<>();
		indexes.put(Collections.PAYMENTS,
				List.of(new Index().on("capturedAt", Sort.Direction.ASC).sparse().named("capturedAt"),
						new Index().on("refunds.at", Sort.Direction.ASC).sparse().named("refundedAt")));
		indexes.put(Collections.EARNINGS, List.of(new Index().on("paidAt", Sort.Direction.ASC).sparse().named("paidAt")));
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

	/** A booking's card is charged when the booking is accepted. */
	private static Date bookingConfirmed(Context ctx, Document payment) {
		Document r = ctx.mongo()
			.getCollection(Collections.RESERVATIONS)
			.find(Filters.eq("_id", payment.get("purposeId")))
			.projection(Projections.include("statusHistory"))
			.first();
		return r == null ? null : r.getList("statusHistory", Document.class, List.of())
			.stream()
			.filter(c -> "CONFIRMED".equals(c.getString("to")))
			.map(c -> c.getDate("at"))
			.filter(Objects::nonNull)
			.findFirst()
			.orElse(null);
	}

	private static Date firstRefundOrStart(Document payment) {
		return payment.getList("refunds", Document.class, List.of())
			.stream()
			.map(r -> r.getDate("at"))
			.filter(Objects::nonNull)
			.findFirst()
			.orElse(payment.getDate("createdAt"));
	}

	private static Date ordersPaid(Context ctx, Document payment) {
		Document o = ctx.mongo()
			.getCollection(Collections.ORDERS)
			.find(Filters.and(Filters.eq("checkoutId", payment.get("purposeId")), Filters.ne("paidAt", null)))
			.projection(Projections.include("paidAt"))
			.sort(Sorts.ascending("paidAt"))
			.first();
		return o == null ? null : o.getDate("paidAt");
	}
}
