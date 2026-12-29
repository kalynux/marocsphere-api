package ma.marocsphere.core.seed;

import java.util.List;

import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

/**
 * The {@code seed} command line (development and test, and a preview when asked for, D-33, D-201):
 *
 * <pre>
 *   java -jar app.jar seed
 *   java -jar app.jar seed --dry-run
 *   java -jar app.jar seed --preview [--dry-run]   (APP_ENV=preview: no staff account)
 * </pre>
 *
 * In Docker: {@code docker compose -f docker-compose.dev.yml run --rm api seed}. Run
 * {@code migrate up} first. {@code SEED_PASSWORD} comes from the environment or {@code .env}.
 * Exit code 0 = done, 1 = refused (production, no password), 2 = wrong usage.
 */
public final class SeedCli {

	static final String USAGE = "usage: seed [--preview] [--dry-run]";

	private SeedCli() {
	}

	record Options(boolean dryRun, boolean preview) {
	}

	/** {@code null} when the arguments are not valid. */
	static Options parse(String[] args) {
		List<String> list = List.of(args);
		if (!List.of("--dry-run", "--preview").containsAll(list) || list.stream().distinct().count() != list.size()) {
			return null;
		}
		return new Options(list.contains("--dry-run"), list.contains("--preview"));
	}

	public static int run(Class<?> application, String[] args) {
		Options options = parse(args);
		if (options == null) {
			System.err.println(USAGE);
			return 2;
		}
		try (ConfigurableApplicationContext ctx = new SpringApplicationBuilder(application)
			.web(WebApplicationType.NONE)
			.run()) {
			String password = ctx.getEnvironment().getProperty("SEED_PASSWORD");
			SeedRunner.Result result = ctx.getBean(SeedRunner.class).run(options.dryRun(), options.preview(), password);
			if (!result.ok()) {
				System.err.println(result.refusal());
				return 1;
			}
			String verb = options.dryRun() ? "would insert" : "inserted";
			for (SeedRunner.SetReport r : result.sets()) {
				System.out.printf("%-20s %s %d, %d already there%n", r.id(), verb, r.inserted(), r.skipped());
			}
			return 0;
		}
	}
}
