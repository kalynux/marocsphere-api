package ma.marocsphere.api;

import java.util.ArrayList;
import java.util.List;

import ma.marocsphere.config.AiProperties;
import ma.marocsphere.config.AppProperties;
import ma.marocsphere.config.FxProperties;
import ma.marocsphere.config.PaymentProperties;
import ma.marocsphere.config.ShippingProperties;
import ma.marocsphere.core.responses.ApiResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code GET /api/public/platform}: what the frontends must tell their visitors about this
 * deployment (D-73). {@code simulated} lists the stand-ins in use (D-49): with {@code PAYMENTS}
 * or {@code SHIPPING} in it, every app shows the "test site: nothing is charged or shipped"
 * banner. Always empty in production, which refuses every stand-in.
 */
@RestController
@RequestMapping("/api/public/platform")
public class PlatformController {

	public enum Simulated {
		PAYMENTS, SHIPPING, ASSISTANT, EXCHANGE_RATES
	}

	public record PlatformView(String environment, List<Simulated> simulated) {
	}

	private final PlatformView view;

	public PlatformController(AppProperties app, PaymentProperties payments, ShippingProperties shipping,
			AiProperties ai, FxProperties fx) {
		List<Simulated> simulated = new ArrayList<>();
		if (payments.provider() == PaymentProperties.Provider.FAKE) {
			simulated.add(Simulated.PAYMENTS);
		}
		if (shipping.carrier() == ShippingProperties.Carrier.FAKE) {
			simulated.add(Simulated.SHIPPING);
		}
		if (ai.provider() == AiProperties.Provider.FAKE) {
			simulated.add(Simulated.ASSISTANT);
		}
		if (fx.provider() == FxProperties.Provider.FAKE) {
			simulated.add(Simulated.EXCHANGE_RATES);
		}
		this.view = new PlatformView(app.environment(), List.copyOf(simulated));
	}

	@GetMapping
	public ApiResponse<PlatformView> get() {
		return ApiResponse.ok(view);
	}
}
