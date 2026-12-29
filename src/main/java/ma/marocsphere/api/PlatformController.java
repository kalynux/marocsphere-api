package ma.marocsphere.api;

import java.util.ArrayList;
import java.util.List;

import ma.marocsphere.config.AiProperties;
import ma.marocsphere.config.AppProperties;
import ma.marocsphere.config.CommunityProperties;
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
 * banner. Always empty in production, which refuses every stand-in. {@code disabled} lists what the
 * owner turned off (D-77): the apps hide it. Production may have some.
 */
@RestController
@RequestMapping("/api/public/platform")
public class PlatformController {

	public enum Simulated {
		PAYMENTS, SHIPPING, ASSISTANT, EXCHANGE_RATES
	}

	public enum Disabled {
		ASSISTANT, PRICE_PREDICTIONS, COMMUNITY
	}

	public record PlatformView(String environment, List<Simulated> simulated, List<Disabled> disabled) {
	}

	private final PlatformView view;

	public PlatformController(AppProperties app, PaymentProperties payments, ShippingProperties shipping,
			AiProperties ai, FxProperties fx, CommunityProperties community) {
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
		List<Disabled> disabled = new ArrayList<>();
		if (ai.isOff()) {
			// One setting for both.
			disabled.add(Disabled.ASSISTANT);
			disabled.add(Disabled.PRICE_PREDICTIONS);
		}
		if (community.isOff()) {
			disabled.add(Disabled.COMMUNITY);
		}
		this.view = new PlatformView(app.environment(), List.copyOf(simulated), List.copyOf(disabled));
	}

	@GetMapping
	public ApiResponse<PlatformView> get() {
		return ApiResponse.ok(view);
	}
}
