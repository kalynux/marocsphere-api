package ma.marocsphere.core.seed;

import java.util.List;

import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

/**
 * The {@code seed} command line (development and test only, D-33):
 *
 * <pre>
 *   java -jar app.jar seed
 *   java -jar app.jar seed --dry-run
 * </pre>
 *
 * In Docker: {@code docker compose -f docker-compose.dev.yml run --rm api seed}. Run
 * {@code migrate up} first. {@code SEED_PASSWORD} comes from the environment or {@code .env}.
 * Exit code 0 = done, 1 = refused (production, no password), 2 = wrong usage.
 */
public final class SeedCli {

	static final String USAGE = "usage: seed [--dry-run]";

	private SeedCli() {
	}

	/** {@code true} / {@code false} = dry-run or not; {@code null} when the arguments are not valid. */
	static Boolean parse(String[] args) {
		List<String> list = List.of(args);
		if (list.isEmpty()) {
			return false;
		}
		if (list.equals(List.of("--dry-run"))) {
			return true;
		}
		return null;
	}

	public static int run(Class<?> application, String[] args) {
		Boolean dryRun = parse(args);
		if (dryRun == null) {
			System.err.println(USAGE);
			return 2;
		}
		try (ConfigurableApplicationContext ctx = new SpringApplicationBuilder(application)
			.web(WebApplicationType.NONE)
			.run()) {
			String password = ctx.getEnvironment().getProperty("SEED_PASSWORD");
			SeedRunner.Result result = ctx.getBean(SeedRunner.class).run(dryRun, password);
			if (!result.ok()) {
				System.err.println(result.refusal());
				return 1;
			}
			String verb = dryRun ? "would insert" : "inserted";
			for (SeedRunner.SetReport r : result.sets()) {
				System.out.printf("%-20s %s %d, %d already there%n", r.id(), verb, r.inserted(), r.skipped());
			}
			return 0;
		}
	}
}
