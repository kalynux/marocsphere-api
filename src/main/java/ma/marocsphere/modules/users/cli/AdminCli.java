package ma.marocsphere.modules.users.cli;

import java.util.List;

import ma.marocsphere.modules.users.services.UserService;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

/**
 * The {@code admin} command line. Creates the main admin account, the only account production
 * starts with (D-33):
 *
 * <pre>
 *   MAIN_ADMIN_PASSWORD=… java -jar app.jar admin create-main --email owner@example.com
 * </pre>
 *
 * In Docker: {@code docker compose run --rm -e MAIN_ADMIN_PASSWORD api admin create-main --email …}.
 * The password comes from the environment, never from the command line (it would stay in the
 * shell history and the process list); at least 12 characters. Run {@code migrate up} first.
 *
 * <p>Safe to re-run: when an ADMIN already exists it does nothing. Exit code 0 = created or
 * already there, 1 = refused (bad email or password, email taken), 2 = wrong usage.
 */
public final class AdminCli {

	static final String USAGE = "usage: admin create-main --email <email>   (password in MAIN_ADMIN_PASSWORD)";

	public static final String PASSWORD_VARIABLE = "MAIN_ADMIN_PASSWORD";

	private AdminCli() {
	}

	/** The email, or null when the arguments are not valid. */
	static String parse(String[] args) {
		List<String> list = List.of(args);
		if (list.size() == 3 && list.get(0).equals("create-main") && list.get(1).equals("--email")
				&& !list.get(2).isBlank()) {
			return list.get(2);
		}
		return null;
	}

	public static int run(Class<?> application, String[] args) {
		String email = parse(args);
		if (email == null) {
			System.err.println(USAGE);
			return 2;
		}
		try (ConfigurableApplicationContext ctx = new SpringApplicationBuilder(application)
			.web(WebApplicationType.NONE)
			.run()) {
			String password = ctx.getEnvironment().getProperty(PASSWORD_VARIABLE);
			UserService.MainAdminResult result = ctx.getBean(UserService.class).createMainAdmin(email, password);
			return report(result);
		}
	}

	static int report(UserService.MainAdminResult result) {
		switch (result) {
			case CREATED -> {
				System.out.println("main admin created; sign in, then unset " + PASSWORD_VARIABLE);
				return 0;
			}
			case ADMIN_EXISTS -> {
				System.out.println("an admin account already exists: nothing done");
				return 0;
			}
			case EMAIL_INVALID -> System.err.println("the email is not valid");
			case EMAIL_TAKEN -> System.err.println("another account already uses this email");
			case PASSWORD_TOO_SHORT -> System.err.println(PASSWORD_VARIABLE + " must be set, at least "
					+ UserService.ADMIN_PASSWORD_MIN + " characters");
			case PASSWORD_TOO_LONG -> System.err.println(PASSWORD_VARIABLE + " must be at most 72 bytes");
		}
		return 1;
	}
}
