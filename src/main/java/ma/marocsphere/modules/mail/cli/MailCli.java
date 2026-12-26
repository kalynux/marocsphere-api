package ma.marocsphere.modules.mail.cli;

import java.time.Clock;
import java.util.UUID;

import ma.marocsphere.config.AppLinksProperties;
import ma.marocsphere.config.EmailProperties;
import ma.marocsphere.modules.mail.dto.MailRecipient;
import ma.marocsphere.modules.mail.dto.NewMail;
import ma.marocsphere.modules.mail.models.MailLanguage;
import ma.marocsphere.modules.mail.models.MailStatus;
import ma.marocsphere.modules.mail.models.MailTemplate;
import ma.marocsphere.modules.mail.models.OutboxMail;
import ma.marocsphere.modules.mail.services.MailSender;
import ma.marocsphere.modules.mail.services.MailService;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;

/**
 * The {@code mail} command line: checks the email settings (launch plan P1.1).
 *
 * <pre>
 *   java -jar app.jar mail test --to someone@example.com
 * </pre>
 *
 * Sends the test mail in French, English and Arabic, the way the API sends every mail (outbox, allow-list,
 * provider), and prints what became of each. Run {@code migrate up} first.
 *
 * <p>Exit code 0 = the three were accepted, 1 = at least one was not, 2 = wrong usage.
 */
public final class MailCli {

	static final String USAGE = "usage: mail test --to <email>";

	private MailCli() {
	}

	/** The address, or null when the arguments are not valid. */
	static String parse(String[] args) {
		return args.length == 3 && args[0].equals("test") && args[1].equals("--to") && EmailProperties.isAddress(args[2])
				? args[2] : null;
	}

	public static int run(Class<?> application, String[] args) {
		String to = parse(args);
		if (to == null) {
			System.err.println(USAGE);
			return 2;
		}
		try (ConfigurableApplicationContext ctx = new SpringApplicationBuilder(application)
			.web(WebApplicationType.NONE)
			.run()) {
			return test(ctx, to);
		}
	}

	static int test(ApplicationContext ctx, String to) {
		MailService mails = ctx.getBean(MailService.class);
		MailSender sender = ctx.getBean(MailSender.class);
		Clock clock = ctx.getBean(Clock.class);
		String site = ctx.getBean(AppLinksProperties.class).site();
		if (ctx.getBean(EmailProperties.class).provider() == EmailProperties.Provider.FAKE) {
			System.out.println("EMAIL_PROVIDER=fake: the mails are kept in memory, nothing leaves");
		}
		String run = "test:" + UUID.randomUUID();
		boolean ok = true;
		for (MailLanguage language : MailLanguage.values()) {
			String key = run + ":" + language.tag();
			mails.write(MailRecipient.address(to, language), NewMail.of(key, MailTemplate.TEST, site));
			sender.sendEvent(key, clock.instant());
			OutboxMail mail = outcome(mails, key);
			System.out.println(language.tag() + ": " + mail.getStatus()
					+ (mail.getLastError() == null ? "" : " (" + mail.getLastError() + ")"));
			ok &= mail.getStatus() == MailStatus.SENT;
		}
		return ok ? 0 : 1;
	}

	/** What became of the mail. A running API may have taken it first: then wait a little for its answer. */
	private static OutboxMail outcome(MailService mails, String key) {
		OutboxMail mail = mails.ofEvent(key).getFirst();
		for (int i = 0; i < 20 && mail.getStatus() == MailStatus.PENDING && mail.getLastError() == null; i++) {
			try {
				Thread.sleep(500);
			}
			catch (InterruptedException ex) {
				Thread.currentThread().interrupt();
				return mail;
			}
			mail = mails.ofEvent(key).getFirst();
		}
		return mail;
	}
}
