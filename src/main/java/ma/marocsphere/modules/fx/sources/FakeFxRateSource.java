package ma.marocsphere.modules.fx.sources;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.Map;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Fixed rates, close to those of late 2026, for development (refused in production). */
@Component
@ConditionalOnProperty(name = "marocsphere.fx.provider", havingValue = "fake")
public class FakeFxRateSource implements FxRateSource {

	static final BigDecimal EUR = new BigDecimal("0.0905");
	static final BigDecimal USD = new BigDecimal("0.0968");

	private final Clock clock;

	public FakeFxRateSource(Clock clock) {
		this.clock = clock;
	}

	@Override
	public String name() {
		return "fake";
	}

	@Override
	public Fetched fetch() {
		return new Fetched(Map.of("EUR", EUR, "USD", USD), clock.instant());
	}
}
