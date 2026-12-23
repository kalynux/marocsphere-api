package ma.marocsphere.modules.fx.controllers;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.modules.fx.services.FxService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code GET /api/public/fx-rates}: approximate EUR / USD prices for foreign visitors (D-39).
 * {@code data} is null when there are no recent rates: show MAD only. Every charge is in MAD.
 * {@code attribution} set: show it, linked, next to the converted prices (the feed's terms).
 */
@RestController
@RequestMapping("/api/public/fx-rates")
public class PublicFxController {

	static final Attribution EXCHANGE_RATE_API = new Attribution("Rates By Exchange Rate API",
			"https://www.exchangerate-api.com");

	private final FxService fx;

	public PublicFxController(FxService fx) {
		this.fx = fx;
	}

	public record Attribution(String text, String url) {
	}

	public record RatesView(String base, Map<String, BigDecimal> rates, Instant updatedAt, Instant fetchedAt,
			Attribution attribution) {
	}

	@GetMapping
	public ApiResponse<RatesView> get() {
		return ApiResponse.ok(fx.current()
			.map(r -> new RatesView(r.base(), r.rates(), r.providerUpdatedAt(), r.fetchedAt(),
					"url".equals(r.source()) ? EXCHANGE_RATE_API : null))
			.orElse(null));
	}
}
