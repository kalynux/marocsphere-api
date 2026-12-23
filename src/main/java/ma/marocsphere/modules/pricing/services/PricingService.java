package ma.marocsphere.modules.pricing.services;

import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import ma.marocsphere.core.ai.AiClient;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.modules.pricing.dto.PricingDtos;
import ma.marocsphere.modules.users.services.UserService;
import org.bson.types.ObjectId;
import org.springframework.stereotype.Service;

/**
 * Predicted prices month by month (3.9, inventory #111, D-62): one call to the pricing workflow
 * for the whole period. Nothing is stored.
 */
@Service
public class PricingService {

	public static final int MAX_MONTHS = 36;

	/** 120 MAD: the legacy dashboards' national reference price. */
	public static final long DEFAULT_REFERENCE_PRICE = 12_000;

	public static final long MAX_REFERENCE_PRICE = 100_000_000;

	public static final String CURRENCY = "MAD";

	private final AiClient ai;

	public PricingService(AiClient ai) {
		this.ai = ai;
	}

	public record Query(String city, String category, String item, String tier, String from, String to,
			Long referencePrice) {
	}

	public PricingDtos.Evolution evolution(Query q) {
		if (q.city() == null || !PricingCatalog.CITIES.contains(q.city())) {
			throw UserService.invalidField("city", "Not one of GET /api/admin/pricing/cities");
		}
		PricingCatalog.Category category = PricingCatalog.category(q.category())
			.orElseThrow(() -> UserService.invalidField("category", "Not one of GET /api/admin/pricing/categories"));
		if (q.item() == null || !category.items().contains(q.item())) {
			throw UserService.invalidField("item", "Not an item of this category");
		}
		String tier = q.tier() == null ? PricingCatalog.TIERS.getFirst() : q.tier();
		if (!PricingCatalog.TIERS.contains(tier)) {
			throw UserService.invalidField("tier", "tier is Standard or Luxury");
		}
		YearMonth from = month(q.from(), "from");
		YearMonth to = month(q.to(), "to");
		if (to.isBefore(from)) {
			throw UserService.invalidField("to", "to is not before from");
		}
		if (from.plusMonths(MAX_MONTHS - 1L).isBefore(to)) {
			throw UserService.invalidField("to", "At most " + MAX_MONTHS + " months");
		}
		long reference = q.referencePrice() == null ? DEFAULT_REFERENCE_PRICE : q.referencePrice();
		if (reference < 1 || reference > MAX_REFERENCE_PRICE) {
			throw UserService.invalidField("referencePrice", "referencePrice is 1 to " + MAX_REFERENCE_PRICE + " centimes");
		}
		List<String> months = new ArrayList<>();
		for (YearMonth m = from; !m.isAfter(to); m = m.plusMonths(1)) {
			months.add(m.toString());
		}
		AiClient.PricingReply reply;
		try {
			reply = ai.pricing(new AiClient.PricingRequest(new ObjectId().toHexString(), q.city(), category.name(),
					q.item(), tier, reference, CURRENCY, months));
		}
		catch (AiClient.Unavailable ex) {
			throw new AppException(ErrorCode.PRICING_UNAVAILABLE, "Price predictions are unavailable, try again");
		}
		Map<String, AiClient.Prediction> byMonth = new HashMap<>();
		for (AiClient.Prediction p : reply.predictions()) {
			byMonth.putIfAbsent(p.month(), p);
		}
		List<PricingDtos.MonthPrediction> out = months.stream().map(m -> {
			AiClient.Prediction p = byMonth.get(m);
			return p == null ? new PricingDtos.MonthPrediction(m, null, null, null)
					: new PricingDtos.MonthPrediction(m, p.price(), p.confidence(), p.region());
		}).toList();
		return new PricingDtos.Evolution(q.city(), category.name(), q.item(), tier, reference, CURRENCY, out);
	}

	private static YearMonth month(String value, String field) {
		if (value == null || value.isBlank()) {
			throw UserService.invalidField(field, field + " is required (yyyy-MM)");
		}
		try {
			return YearMonth.parse(value.strip());
		}
		catch (DateTimeParseException ex) {
			throw UserService.invalidField(field, field + " is yyyy-MM");
		}
	}
}
