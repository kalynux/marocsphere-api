package ma.marocsphere.core.seed;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import ma.marocsphere.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Runs every {@link SeedSet} in id order. Refuses, before writing anything, when:
 * <ul>
 *   <li>{@code APP_ENV} is {@code production}: its database starts empty except the main admin
 *       (D-33);</li>
 *   <li>{@code APP_ENV} is {@code preview} and {@code --preview} was not given (D-201). With it, the
 *       invented catalogue goes in without any staff account: a preview is on the internet;</li>
 *   <li>{@code SEED_PASSWORD} is missing or shorter than {@value #MIN_PASSWORD_LENGTH}
 *       characters. The repository is public, so a password written in the code would open every
 *       seeded account on any server that ran the seed, including the {@code :test} one.</li>
 * </ul>
 */
@Component
public class SeedRunner {

	static final int MIN_PASSWORD_LENGTH = 12;

	private static final Logger log = LoggerFactory.getLogger(SeedRunner.class);

	private final List<SeedSet> sets;
	private final MongoTemplate mongo;
	private final AppProperties app;

	public SeedRunner(List<SeedSet> sets, MongoTemplate mongo, AppProperties app) {
		this.sets = sets.stream().sorted(Comparator.comparing(SeedSet::id)).toList();
		this.mongo = mongo;
		this.app = app;
	}

	/** {@code refusal} is null when the run happened; otherwise nothing was written. */
	public record Result(String refusal, List<SetReport> sets) {
		public boolean ok() {
			return refusal == null;
		}
	}

	public record SetReport(String id, int inserted, int skipped) {
	}

	public Result run(boolean dryRun, String password) {
		return run(dryRun, false, password);
	}

	/** {@code preview}: the caller knows that this database is a preview's, on the internet. */
	public Result run(boolean dryRun, boolean preview, String password) {
		if (app.isProduction()) {
			return new Result("refusing to seed: APP_ENV is " + app.environment()
					+ " (D-33: its database starts empty)", List.of());
		}
		if (app.isHosted() && !preview) {
			return new Result("refusing to seed: APP_ENV is " + app.environment()
					+ ", which is on the internet. Add --preview for the invented data without staff accounts (D-201)",
					List.of());
		}
		if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
			return new Result("SEED_PASSWORD must be set, at least " + MIN_PASSWORD_LENGTH
					+ " characters: every seeded account logs in with it", List.of());
		}
		String hash = new BCryptPasswordEncoder().encode(password);
		Instant now = Instant.now();
		List<SetReport> reports = new ArrayList<>();
		for (SeedSet set : sets) {
			SeedContext ctx = new SeedContext(mongo, dryRun, !app.isHosted(), log, hash, now);
			set.apply(ctx);
			reports.add(new SetReport(set.id(), ctx.inserted(), ctx.skipped()));
			log.info("seed {}: {} {}, {} already there", set.id(), dryRun ? "would insert" : "inserted",
					ctx.inserted(), ctx.skipped());
		}
		return new Result(null, reports);
	}

	List<String> ids() {
		return sets.stream().map(SeedSet::id).toList();
	}
}
