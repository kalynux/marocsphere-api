package ma.marocsphere.core.ai;

/**
 * {@code AI_PROVIDER=none} (launch plan P1.14, D-77): nobody to ask. {@link AiOffRoutes} refuses the requests
 * before they come here.
 */
public class NoAiClient implements AiClient {

	@Override
	public String name() {
		return "none";
	}

	@Override
	public AssistantReply assistant(AssistantRequest request) {
		throw new Unavailable("The assistant is turned off");
	}

	@Override
	public PricingReply pricing(PricingRequest request) {
		throw new Unavailable("Price predictions are turned off");
	}

	@Override
	public Health health() {
		return Health.OFF;
	}
}
