package ma.marocsphere.modules.payouts.cli;

import java.util.List;

import ma.marocsphere.modules.payouts.services.PayoutRibs;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

/**
 * The {@code payouts} command line: the step that lets the encryption key change (launch plan P1.11, D-81;
 * deploy/README.md, "Changing the encryption key").
 *
 * <pre>
 *   java -jar app.jar payouts encrypt-ribs [--dry-run]
 * </pre>
 *
 * Encrypts with {@code DATA_ENCRYPTION_KEY} every RIB stored under one of {@code DATA_ENCRYPTION_OLD_KEYS},
 * or still readable. It can run while the API runs, and twice.
 *
 * <p>Exit code 0 = none is left, 1 = some could not be read (their key is missing), 2 = wrong usage.
 */
public final class PayoutCli {

	static final String USAGE = "usage: payouts encrypt-ribs [--dry-run]";

	private PayoutCli() {
	}

	/** {@code true} / {@code false} = dry-run or not; {@code null} when the arguments are not valid. */
	static Boolean parse(String[] args) {
		List<String> list = List.of(args);
		if (list.equals(List.of("encrypt-ribs"))) {
			return false;
		}
		if (list.equals(List.of("encrypt-ribs", "--dry-run"))) {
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
			return encryptRibs(ctx.getBean(PayoutRibs.class), dryRun);
		}
	}

	static int encryptRibs(PayoutRibs ribs, boolean dryRun) {
		PayoutRibs.Result result = ribs.encryptAll(dryRun);
		System.out.printf("%s %d RIB(s) with the current key%n", dryRun ? "would encrypt" : "encrypted", result.done());
		if (result.unreadable() > 0) {
			System.err.printf("%d RIB(s) cannot be read, left as they are: add their key to DATA_ENCRYPTION_OLD_KEYS%n",
					result.unreadable());
			return 1;
		}
		return 0;
	}
}
