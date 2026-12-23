package ma.marocsphere.core.seed.sets;

import java.time.Instant;
import java.util.Date;
import java.util.List;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.seed.SeedContext;
import ma.marocsphere.core.seed.SeedIds;
import ma.marocsphere.core.seed.SeedSet;
import org.bson.Document;
import org.springframework.stereotype.Component;

/**
 * client1's cart (3.11): two artisans, so two groups at checkout, and the out-of-stock
 * babouches, to show a flagged line. client2's cart is empty.
 */
@Component
public class CartSeed implements SeedSet {

	static final Instant ADDED = Instant.parse("2026-12-20T18:00:00Z");

	@Override
	public String id() {
		return "11-cart";
	}

	@Override
	public void apply(SeedContext ctx) {
		ctx.insertIfAbsent(Collections.CARTS, new Document("_id", SeedIds.of(SeedIds.CARTS, 1))
			.append("version", 0L)
			.append("clientId", SeedIds.of(SeedIds.CLIENTS, 1))
			.append("lines", List.of(
					line(1, 1, 2, 0), // the Safi tajine, artisan1
					line(3, 2, 1, 1), // the Chouara bag, artisan2
					line(4, 2, 1, 2))) // the babouches: out of stock
			.append("createdAt", Date.from(ADDED))
			.append("updatedAt", Date.from(ADDED.plusSeconds(120))));
	}

	private static Document line(int product, int artisan, int quantity, int minute) {
		return new Document("productId", SeedIds.of(SeedIds.PRODUCTS, product))
			.append("artisanId", SeedIds.of(SeedIds.ARTISANS, artisan))
			.append("quantity", quantity)
			.append("addedAt", Date.from(ADDED.plusSeconds(minute * 60L)));
	}
}
