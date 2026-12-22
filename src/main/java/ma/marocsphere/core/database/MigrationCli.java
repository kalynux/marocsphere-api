package ma.marocsphere.core.database;

import java.util.List;

import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

/**
 * The {@code migrate} command line:
 *
 * <pre>
 *   java -jar app.jar migrate status
 *   java -jar app.jar migrate up
 *   java -jar app.jar migrate up --dry-run
 * </pre>
 *
 * In Docker: {@code docker compose run --rm api migrate up}. Exit code 0 = success,
 * 1 = a migration failed, 2 = wrong usage.
 */
public final class MigrationCli {

	static final String USAGE = "usage: migrate status | migrate up [--dry-run]";

	record Command(String action, boolean dryRun) {
	}

	private MigrationCli() {
	}

	/** Parses the arguments after {@code migrate}; {@code null} when they are not valid. */
	static Command parse(String[] args) {
		List<String> list = List.of(args);
		if (list.equals(List.of("status"))) {
			return new Command("status", false);
		}
		if (list.equals(List.of("up"))) {
			return new Command("up", false);
		}
		if (list.equals(List.of("up", "--dry-run"))) {
			return new Command("up", true);
		}
		return null;
	}

	public static int run(Class<?> application, String[] args) {
		Command command = parse(args);
		if (command == null) {
			System.err.println(USAGE);
			return 2;
		}
		try (ConfigurableApplicationContext ctx = new SpringApplicationBuilder(application)
			.web(WebApplicationType.NONE)
			.run()) {
			MigrationRunner runner = ctx.getBean(MigrationRunner.class);
			if (command.action().equals("status")) {
				printStatus(runner);
				return 0;
			}
			MigrationRunner.Result result = runner.up(command.dryRun());
			String verb = command.dryRun() ? "would apply" : "applied";
			System.out.println(verb + ": " + (result.applied().isEmpty() ? "nothing" : String.join(", ", result.applied())));
			if (!result.ok()) {
				System.err.println("FAILED: " + result.failedId() + " — " + result.error());
				return 1;
			}
			return 0;
		}
	}

	private static void printStatus(MigrationRunner runner) {
		List<MigrationRunner.Report> reports = runner.status();
		if (reports.isEmpty()) {
			System.out.println("no migrations");
		}
		for (MigrationRunner.Report r : reports) {
			System.out.printf("%-9s %-40s %s%n", r.status(), r.id(), r.description());
		}
	}
}
