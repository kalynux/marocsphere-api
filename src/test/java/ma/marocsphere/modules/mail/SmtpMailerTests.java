package ma.marocsphere.modules.mail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import java.io.ByteArrayInputStream;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Properties;

import jakarta.mail.Multipart;
import jakarta.mail.Part;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import ma.marocsphere.config.EmailProperties;
import ma.marocsphere.modules.mail.mailers.MailFailure;
import ma.marocsphere.modules.mail.mailers.OutgoingMail;
import ma.marocsphere.modules.mail.mailers.SmtpMailer;
import ma.marocsphere.support.TestSmtpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** What leaves for the mail server, and what its refusals mean (D-79). */
class SmtpMailerTests {

	static final String PASSWORD = "app-password-of-the-test";

	static final OutgoingMail MAIL = new OutgoingMail("0123456789abcdef01234567", "amina@example.test",
			"Réservation confirmée مرحباً", "<p>Bonjour é مرحباً</p>", "Bonjour é مرحباً");

	TestSmtpServer server;

	@BeforeEach
	void start() throws Exception {
		server = new TestSmtpServer();
	}

	@AfterEach
	void stop() throws Exception {
		server.close();
	}

	static SmtpMailer mailer(int port, EmailProperties.Security security) {
		return new SmtpMailer(new EmailProperties(EmailProperties.Provider.SMTP, "hello@example.test", "MarocSphère",
				"support@example.test", List.of(), null, null, new EmailProperties.Smtp("localhost", port, security,
						"sender@example.test", PASSWORD, Duration.ofSeconds(2), Duration.ofSeconds(2))));
	}

	MailFailure refused() {
		return catchThrowableOfType(MailFailure.class,
				() -> mailer(server.port(), EmailProperties.Security.NONE).send(MAIL));
	}

	@Test
	void aMailLeavesWithItsTwoPartsAndTheCompanyAsSender() throws Exception {
		mailer(server.port(), EmailProperties.Security.NONE).send(MAIL);

		assertThat(server.mails()).hasSize(1);
		MimeMessage m = new MimeMessage(Session.getInstance(new Properties()),
				new ByteArrayInputStream(server.mails().getFirst().getBytes(StandardCharsets.UTF_8)));
		assertThat(m.getSubject()).isEqualTo(MAIL.subject());
		assertThat(m.getFrom()[0].toString()).contains("hello@example.test");
		assertThat(m.getReplyTo()[0].toString()).isEqualTo("support@example.test");
		assertThat(m.getAllRecipients()[0].toString()).isEqualTo("amina@example.test");
		assertThat(m.getMessageID()).as("the same at every attempt").isEqualTo("<" + MAIL.id() + "@example.test>");
		assertThat(m.getHeader("Auto-Submitted")).containsExactly("auto-generated");
		assertThat(part(m, "text/plain")).isEqualTo(MAIL.text());
		assertThat(part(m, "text/html")).isEqualTo(MAIL.html());
	}

	/** The text of the first part of this type, wherever it is. */
	static String part(Part p, String type) throws Exception {
		if (p.isMimeType(type)) {
			return ((String) p.getContent()).strip();
		}
		if (p.getContent() instanceof Multipart parts) {
			for (int i = 0; i < parts.getCount(); i++) {
				String found = part(parts.getBodyPart(i), type);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}

	@ParameterizedTest
	@ValueSource(strings = { "550-5.1.1 The email account does not exist <amina@example.test>\r\n550 5.1.1 Try again",
			"553 5.1.3 The recipient address <amina@example.test> is not valid", "550 5.1.2 Bad domain" })
	void anAddressThatDoesNotExistIsRefusedForGood(String answer) {
		server.answer("RCPT", answer);
		MailFailure failure = refused();
		assertThat(failure.kind()).isEqualTo(MailFailure.Kind.ADDRESS_REFUSED);
		assertThat(failure).hasMessageNotContaining("amina@example.test");
	}

	/** None of these says the address is wrong: the account must not be marked. */
	@ParameterizedTest
	@ValueSource(strings = { "452 4.2.2 The mailbox is full", "552 5.2.2 The mailbox is full",
			"450 4.2.1 Receiving mail too fast", "550 5.7.1 Unauthenticated mail refused", "550 Refused" })
	void anyOtherRefusalOfTheAddressIsTriedAgain(String answer) {
		server.answer("RCPT", answer);
		assertThat(refused().kind()).isEqualTo(MailFailure.Kind.TRY_LATER);
	}

	@Test
	void aRefusedBodyIsTriedAgain() {
		server.answer("BODY", "550 5.7.1 Looks like spam");
		assertThat(refused().kind()).isEqualTo(MailFailure.Kind.TRY_LATER);
	}

	@ParameterizedTest
	@ValueSource(strings = { "MAIL", "RCPT", "BODY" })
	void theDailyLimitStopsEveryMailAndBlamesNoAddress(String command) {
		server.answer(command, "550 5.4.5 Daily user sending limit exceeded");
		assertThat(refused().kind()).isEqualTo(MailFailure.Kind.SERVER_UNAVAILABLE);
	}

	/** The server speaks of itself: asking again for the next mail would be useless. */
	@ParameterizedTest
	@ValueSource(strings = { "421 4.7.0 Try again later, closing connection", "451 4.3.0 Temporary server error" })
	void aServerInTroubleStopsEveryMail(String answer) {
		for (String command : List.of("MAIL", "RCPT", "BODY")) {
			server.answer(command, answer);
			assertThat(refused().kind()).as(command).isEqualTo(MailFailure.Kind.SERVER_UNAVAILABLE);
			server.answer(command, "250 OK");
		}
	}

	@Test
	void aRefusedSignInStopsEveryMailAndNeverShowsThePassword() {
		server.answer("AUTH", "535 5.7.8 Username and Password not accepted");
		MailFailure failure = refused();
		assertThat(failure.kind()).isEqualTo(MailFailure.Kind.SERVER_UNAVAILABLE);
		assertThat(failure).hasMessageContaining("SMTP_PASSWORD").hasMessageNotContaining(PASSWORD);
	}

	@Test
	void noServerIsServerUnavailable() throws Exception {
		int closed;
		try (ServerSocket s = new ServerSocket(0)) {
			closed = s.getLocalPort();
		}
		MailFailure failure = catchThrowableOfType(MailFailure.class,
				() -> mailer(closed, EmailProperties.Security.NONE).send(MAIL));
		assertThat(failure.kind()).isEqualTo(MailFailure.Kind.SERVER_UNAVAILABLE);
	}

	/** The password never travels in clear when STARTTLS is asked for. */
	@Test
	void aServerWithoutTlsGetsNeitherPasswordNorMail() {
		MailFailure failure = catchThrowableOfType(MailFailure.class,
				() -> mailer(server.port(), EmailProperties.Security.STARTTLS).send(MAIL));
		assertThat(failure.kind()).isEqualTo(MailFailure.Kind.SERVER_UNAVAILABLE);
		assertThat(server.commands()).noneMatch(c -> c.startsWith("AUTH") || c.startsWith("MAIL"));
	}
}
