package ma.marocsphere;

import java.util.Arrays;

import ma.marocsphere.core.database.MigrationCli;
import ma.marocsphere.core.seed.SeedCli;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Entry point. Two ways to start the same jar:
 *
 * <pre>
 *   java -jar app.jar                      → the HTTP API
 *   java -jar app.jar migrate status       → list migrations and whether each has run
 *   java -jar app.jar migrate up [--dry-run] → apply pending migrations, then exit
 *   java -jar app.jar seed [--dry-run]     → development / test data (refused in production)
 * </pre>
 *
 * The migration commands start Spring without the web server, run, and exit with a
 * non-zero code on failure — so they can be used from a deploy script or CI.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class MarocSphereApplication {

	public static void main(String[] args) {
		if (args.length > 0 && args[0].equals("migrate")) {
			System.exit(MigrationCli.run(MarocSphereApplication.class, Arrays.copyOfRange(args, 1, args.length)));
		}
		if (args.length > 0 && args[0].equals("seed")) {
			System.exit(SeedCli.run(MarocSphereApplication.class, Arrays.copyOfRange(args, 1, args.length)));
		}
		SpringApplication.run(MarocSphereApplication.class, args);
	}
}
