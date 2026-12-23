package ma.marocsphere.modules.pricing.dto;

import java.util.List;

/** What {@code /api/admin/pricing} answers (3.9, inventory #111–113). */
public final class PricingDtos {

	private PricingDtos() {
	}

	/** {@code price} in centimes, null when the workflow gave none for that month. */
	public record MonthPrediction(String month, Long price, Double confidence, String region) {
	}

	/** {@code referencePrice} in centimes; {@code months} from {@code from} to {@code to}, in order. */
	public record Evolution(String city, String category, String item, String tier, long referencePrice,
			String currency, List<MonthPrediction> months) {
	}
}
