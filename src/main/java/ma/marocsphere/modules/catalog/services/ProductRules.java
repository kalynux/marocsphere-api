package ma.marocsphere.modules.catalog.services;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import ma.marocsphere.core.common.CustomsData;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.modules.catalog.dto.ProductRequest;
import ma.marocsphere.modules.catalog.models.Product;
import ma.marocsphere.modules.catalog.models.SaleOption;
import ma.marocsphere.modules.catalog.models.WorkshopOption;

/** What a request must hold, and what a product needs to be published (ADR-002 D-1). */
final class ProductRules {

	static final String MAD = "MAD";

	private static final String MOROCCO = "MA";

	/** A workshop's default notice: the artisan has time to confirm (ADR-002 D-2). */
	static final int DEFAULT_NOTICE_HOURS = 24;

	private ProductRules() {
	}

	/** The options as stored. An enabled one must be complete: every gap is one field error. */
	static Options options(ProductRequest req) {
		Map<String, String> missing = new LinkedHashMap<>();
		SaleOption sale = null;
		if (req.sale() != null) {
			ProductRequest.Sale s = req.sale();
			if (s.enabled()) {
				require(missing, "sale.price", s.price(), "A price is required to sell the product");
				require(missing, "sale.stock", s.stock(), "Stock is required to sell the product");
				require(missing, "sale.weightGrams", s.weightGrams(), "Weight is required to ship the product");
				require(missing, "sale.lengthCm", s.lengthCm(), "The box size is required to ship the product");
				require(missing, "sale.widthCm", s.widthCm(), "The box size is required to ship the product");
				require(missing, "sale.heightCm", s.heightCm(), "The box size is required to ship the product");
			}
			sale = new SaleOption(s.enabled(), s.price(), MAD, s.stock(), s.weightGrams(), s.lengthCm(), s.widthCm(),
					s.heightCm(), customs(s.customs()));
		}
		WorkshopOption workshop = null;
		if (req.workshop() != null) {
			ProductRequest.Workshop w = req.workshop();
			if (w.enabled()) {
				require(missing, "workshop.pricePerPerson", w.pricePerPerson(), "A price per person is required");
				require(missing, "workshop.durationMinutes", w.durationMinutes(), "A duration is required");
				require(missing, "workshop.maxParticipants", w.maxParticipants(), "maxParticipants is required");
				require(missing, "workshop.meetingAddress", w.meetingAddress(), "Where the workshop takes place is required");
			}
			if (w.meetingAddress() != null && !MOROCCO.equals(w.meetingAddress().countryCode())) {
				missing.put("workshop.meetingAddress.countryCode", "The workshop takes place in Morocco (MA)");
			}
			workshop = new WorkshopOption(w.enabled(), w.pricePerPerson(), MAD, w.durationMinutes(), w.maxParticipants(),
					w.minNoticeHours() == null ? DEFAULT_NOTICE_HOURS : w.minNoticeHours(), blankToNull(w.description()),
					w.meetingAddress() == null ? null : w.meetingAddress().toAddress(null, null));
		}
		if (!missing.isEmpty()) {
			throw new AppException(ErrorCode.VALIDATION_ERROR, ErrorCode.VALIDATION_ERROR.defaultMessage(),
					Map.of("fields", missing));
		}
		return new Options(sale, workshop);
	}

	record Options(SaleOption sale, WorkshopOption workshop) {
	}

	/** As typed, tidied; null when nothing was filled in. The country alone is nothing: a form sends its default. */
	private static CustomsData customs(ProductRequest.Customs c) {
		if (c == null) {
			return null;
		}
		String code = blankToNull(c.hsCode());
		String description = blankToNull(c.description());
		String material = blankToNull(c.material());
		if (code == null && description == null && material == null) {
			return null;
		}
		String origin = blankToNull(c.countryOfOrigin());
		return new CustomsData(code == null ? null : code.replaceAll("[ .]", ""), description, material,
				origin == null ? MOROCCO : origin);
	}

	/**
	 * Why the product cannot be published; empty when it can. {@code shipsAbroad}: its artisan exports, so a
	 * product for sale needs its customs data (D-97). A product already published may have problems: its
	 * artisan started to export later. It stays on the marketplace, for Morocco only.
	 */
	static List<String> publishProblems(Product p, boolean shipsAbroad) {
		List<String> problems = new ArrayList<>();
		if (!p.isSaleEnabled() && !p.isWorkshopEnabled()) {
			problems.add("Enable the sale, the workshop, or both");
		}
		if (shipsAbroad && p.isSaleEnabled()) {
			CustomsData c = p.getSale().customs();
			if (c == null || c.hsCode() == null) {
				problems.add("Give the HS code to ship the product abroad");
			}
			if (c == null || c.description() == null) {
				problems.add("Describe the product for customs, in English, to ship it abroad");
			}
			if (c == null || c.material() == null) {
				problems.add("Give the main material, in English, to ship the product abroad");
			}
		}
		return problems;
	}

	static void requirePublishable(Product p, boolean shipsAbroad) {
		List<String> problems = publishProblems(p, shipsAbroad);
		if (!problems.isEmpty()) {
			throw new AppException(ErrorCode.PRODUCT_NOT_PUBLISHABLE, ErrorCode.PRODUCT_NOT_PUBLISHABLE.defaultMessage(),
					Map.of("problems", problems));
		}
	}

	private static void require(Map<String, String> missing, String field, Object value, String message) {
		if (value == null) {
			missing.put(field, message);
		}
	}

	static String blankToNull(String s) {
		return s == null || s.isBlank() ? null : s.trim();
	}
}
