package ma.marocsphere.modules.fx.services;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import ma.marocsphere.core.jobs.JobRuns;
import ma.marocsphere.modules.fx.models.FxRates;
import ma.marocsphere.modules.fx.sources.FxRateSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Service;

/**
 * Display rates from MAD to EUR and USD (3.13, ADR-002 D-9, D-39). Fetched once a day; shown
 * only while they are less than {@value #STALE_HOURS} hours old, so a feed that stops answering
 * makes the pages fall back to MAD rather than show old prices. With {@code FX_PROVIDER=none}
 * there are never any.
 */
@Service
public class FxService {

	private static final Logger log = LoggerFactory.getLogger(FxService.class);

	public static final List<String> CURRENCIES = List.of("EUR", "USD");

	static final long STALE_HOURS = 72;

	/** Asked again once the rates are this old (the source changes them once a day). */
	static final Duration REFRESH_AFTER = Duration.ofHours(23);

	private final MongoTemplate mongo;
	private final Optional<FxRateSource> source;
	private final Clock clock;

	public FxService(MongoTemplate mongo, ObjectProvider<FxRateSource> source, Clock clock) {
		this.mongo = mongo;
		this.source = Optional.ofNullable(source.getIfAvailable());
		this.clock = clock;
	}

	/** The rates to show, or empty: none yet, too old, or no source. */
	public Optional<FxRates> current() {
		if (source.isEmpty()) {
			return Optional.empty();
		}
		FxRates rates = mongo.findById(FxRates.ID, FxRates.class);
		Instant now = clock.instant();
		if (rates == null || rates.fetchedAt() == null
				|| rates.fetchedAt().isBefore(now.minus(Duration.ofHours(STALE_HOURS)))) {
			return Optional.empty();
		}
		return Optional.of(rates);
	}

	/** Asks the source unless the rates are recent. True when new rates were stored. */
	public boolean refreshIfDue() {
		if (source.isEmpty()) {
			return false;
		}
		FxRates rates = mongo.findById(FxRates.ID, FxRates.class);
		if (rates != null && rates.fetchedAt() != null && rates.fetchedAt().isAfter(clock.instant().minus(REFRESH_AFTER))) {
			return false;
		}
		return refresh();
	}

	/** Asks the source now. A failure is logged; the rates kept stay until they are too old. */
	public boolean refresh() {
		if (source.isEmpty()) {
			return false;
		}
		FxRateSource s = source.get();
		try {
			FxRateSource.Fetched f = s.fetch();
			mongo.save(new FxRates(FxRates.ID, "MAD", f.rates(), s.name(), f.updatedAt(), clock.instant()));
			return true;
		}
		catch (RuntimeException ex) {
			log.warn("could not fetch the display rates from {}: {}", s.name(), ex.toString());
			JobRuns.itemFailed("rates", ex);
			return false;
		}
	}

	/** {@code url}: the pages must credit ExchangeRate-API when its feed is used. */
	public String sourceName() {
		return source.map(FxRateSource::name).orElse("none");
	}
}
