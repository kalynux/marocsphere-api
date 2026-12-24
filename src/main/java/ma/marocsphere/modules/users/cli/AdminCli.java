package ma.marocsphere.modules.users.cli;

import java.util.List;

import ma.marocsphere.config.AppProperties;
import ma.marocsphere.modules.users.services.UserService;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

/**
 * The {@code admin} command line: the two accounts the API never creates.
 *
 * <pre>
 *   MAIN_ADMIN_PASSWORD=… java -jar app.jar admin create-main --email owner@example.com
 *   DEVELOPER_PASSWORD=…  java -jar app.jar admin create-developer --email dev@example.com
 * </pre>
 *
 * <ul>
 * <li>{@code create-main}: the main SUPER_ADMIN, the only account production starts with (D-33,
 * D-64). Safe to re-run: when a SUPER_ADMIN already exists it does nothing.</li>
 * <li>{@code create-developer}: a DEVELOPER (level 0, D-64), who can do everything, the
 * SUPER_ADMINs and their permissions included. Refused in production and preview unless
 * {@code --allow-production} is added, so that one is never made there by mistake.</li>
 * </ul>
 *
 * In Docker: {@code docker compose run --rm -e MAIN_ADMIN_PASSWORD api admin create-main --email …}.
 * The password comes from the environment, never from the command line (it would stay in the
 * shell history and the process list); at least 12 characters. Run {@code migrate up} first.
 *
 * <p>Exit code 0 = created or already there, 1 = refused (bad email or password, email taken,
 * production), 2 = wrong usage.
 */
public final class AdminCli {

	static final String USAGE = """
			usage: admin create-main --email <email>        (password in MAIN_ADMIN_PASSWORD)
			       admin create-developer --email <email> [--allow-production]
			                                                (password in DEVELOPER_PASSWORD)""";

	public static final String PASSWORD_VARIABLE = "MAIN_ADMIN_PASSWORD";

	public static final String DEVELOPER_PASSWORD_VARIABLE = "DEVELOPER_PASSWORD";

	private AdminCli() {
	}

	enum Kind {
		MAIN, DEVELOPER
	}

	/** One parsed command line. */
	record Command(Kind kind, String email, boolean allowProduction) {

		String passwordVariable() {
			return kind == Kind.MAIN ? PASSWORD_VARIABLE : DEVELOPER_PASSWORD_VARIABLE;
		}
	}

	/** The command, or null when the arguments are not valid. */
	static Command parse(String[] args) {
		List<String> list = List.of(args);
		if (list.size() < 3 || !list.get(1).equals("--email") || list.get(2).isBlank()) {
			return null;
		}
		if (list.get(0).equals("create-main") && list.size() == 3) {
			return new Command(Kind.MAIN, list.get(2), false);
		}
		if (list.get(0).equals("create-developer")) {
			if (list.size() == 3) {
				return new Command(Kind.DEVELOPER, list.get(2), false);
			}
			if (list.size() == 4 && list.get(3).equals("--allow-production")) {
				return new Command(Kind.DEVELOPER, list.get(2), true);
			}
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
			String password = ctx.getEnvironment().getProperty(command.passwordVariable());
			UserService users = ctx.getBean(UserService.class);
			if (command.kind() == Kind.MAIN) {
				return report(command, users.createMainAdmin(command.email(), password));
			}
			String environment = ctx.getBean(AppProperties.class).environment();
			if (refusedInProduction(command, environment)) {
				System.err.println("refused: APP_ENV is " + environment
						+ "; add --allow-production if a developer account is really wanted there");
				return 1;
			}
			return report(command, users.createDeveloper(command.email(), password));
		}
	}

	static boolean refusedInProduction(Command command, String environment) {
		return command.kind() == Kind.DEVELOPER && !command.allowProduction() && new AppProperties(environment).isHosted();
	}

	static int report(UserService.MainAdminResult result) {
		return report(new Command(Kind.MAIN, "", false), result);
	}

	static int report(Command command, UserService.MainAdminResult result) {
		String variable = command.passwordVariable();
		switch (result) {
			case CREATED -> {
				System.out.println((command.kind() == Kind.MAIN ? "main super admin" : "developer account")
						+ " created; sign in, then unset " + variable);
				return 0;
			}
			case ADMIN_EXISTS -> {
				System.out.println("a SUPER_ADMIN account already exists: nothing done");
				return 0;
			}
			case EMAIL_INVALID -> System.err.println("the email is not valid");
			case EMAIL_TAKEN -> System.err.println("another account already uses this email");
			case PASSWORD_TOO_SHORT -> System.err.println(variable + " must be set, at least "
					+ UserService.ADMIN_PASSWORD_MIN + " characters");
			case PASSWORD_TOO_LONG -> System.err.println(variable + " must be at most 72 bytes");
		}
		return 1;
	}
}
