package ma.marocsphere;

import java.util.Arrays;

import ma.marocsphere.core.database.MigrationCli;
import ma.marocsphere.core.seed.SeedCli;
import ma.marocsphere.modules.mail.cli.MailCli;
import ma.marocsphere.modules.payouts.cli.PayoutCli;
import ma.marocsphere.modules.users.cli.AdminCli;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Entry point. Several ways to start the same jar:
 *
 * <pre>
 *   java -jar app.jar                        → the HTTP API
 *   java -jar app.jar migrate status         → list migrations and whether each has run
 *   java -jar app.jar migrate up [--dry-run] → apply pending migrations, then exit
 *   java -jar app.jar seed [--dry-run]       → development / test data (refused in production)
 *   java -jar app.jar admin create-main --email X → the main admin (password in MAIN_ADMIN_PASSWORD)
 *   java -jar app.jar mail test --to X       → the test mail in the three languages
 *   java -jar app.jar payouts encrypt-ribs   → every RIB under the current key (a key change)
 * </pre>
 *
 * The commands start Spring without the web server, run, and exit with a non-zero code on
 * failure — so they can be used from a deploy script or CI.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class MarocSphereApplication {

	public static void main(String[] args) {
		if (args.length > 0) {
			String[] rest = Arrays.copyOfRange(args, 1, args.length);
			switch (args[0]) {
				case "migrate" -> System.exit(MigrationCli.run(MarocSphereApplication.class, rest));
				case "seed" -> System.exit(SeedCli.run(MarocSphereApplication.class, rest));
				case "admin" -> System.exit(AdminCli.run(MarocSphereApplication.class, rest));
				case "mail" -> System.exit(MailCli.run(MarocSphereApplication.class, rest));
				case "payouts" -> System.exit(PayoutCli.run(MarocSphereApplication.class, rest));
				default -> {
					// Anything else (e.g. --server.port=…) is for the HTTP API.
				}
			}
		}
		SpringApplication.run(MarocSphereApplication.class, args);
	}
}
