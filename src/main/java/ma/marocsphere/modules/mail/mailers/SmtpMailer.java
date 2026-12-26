package ma.marocsphere.modules.mail.mailers;

import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import jakarta.mail.AuthenticationFailedException;
import jakarta.mail.MessagingException;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import ma.marocsphere.config.EmailProperties;
import org.eclipse.angus.mail.smtp.SMTPAddressFailedException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

/**
 * {@code EMAIL_PROVIDER=smtp} (D-79): a mail server, Gmail today. One connection per mail: they are
 * few, and a connection left open is closed by the server.
 *
 * <p>SMTP has no key against sending twice: if this process stops after the server accepted the mail and
 * before that is recorded, or if the server accepts it but answers after {@code SMTP_TIMEOUT}, the mail
 * leaves again. Both copies carry the same {@code Message-ID}.
 */
@Component
@ConditionalOnProperty(name = "marocsphere.email.provider", havingValue = "smtp")
public class SmtpMailer implements Mailer {

	/**
	 * The answers that say the address itself does not exist or cannot be written to (RFC 3463):
	 * no such mailbox, no such domain, wrong syntax, moved, domain that takes no mail. Any other refusal
	 * (full mailbox, spam filter, our own limit) says nothing about the address.
	 */
	private static final Set<String> NO_SUCH_ADDRESS = Set.of("5.1.1", "5.1.2", "5.1.3", "5.1.6", "5.1.10");

	/** Gmail's daily limit, answered like a refusal of the mail. */
	private static final String LIMIT_REACHED = "5.4.5";

	/** "Service not available, closing": the server speaks of itself, whatever it was asked. So does 4.3.x. */
	private static final String CLOSING = "421";

	private static final String SERVER_TROUBLE = "4.3.";

	private static final Pattern ENHANCED_CODE = Pattern.compile("^\\d{3}[ -](\\d\\.\\d{1,3}\\.\\d{1,3})\\b");

	private static final Pattern ADDRESS = Pattern.compile("[^\\s<>@]+@[^\\s<>@]+");

	private static final Logger log = LoggerFactory.getLogger(SmtpMailer.class);

	private final EmailProperties props;
	private final Session session;

	public SmtpMailer(EmailProperties props) {
		this.props = props;
		EmailProperties.Smtp smtp = props.smtp();
		Properties p = new Properties();
		p.put("mail.smtp.host", smtp.host());
		p.put("mail.smtp.port", Integer.toString(smtp.port()));
		p.put("mail.smtp.auth", Boolean.toString(smtp.signsIn()));
		p.put("mail.smtp.connectiontimeout", Long.toString(smtp.connectTimeout().toMillis()));
		p.put("mail.smtp.timeout", Long.toString(smtp.timeout().toMillis()));
		p.put("mail.smtp.writetimeout", Long.toString(smtp.timeout().toMillis()));
		p.put("mail.smtp.ssl.checkserveridentity", "true");
		switch (smtp.security()) {
			case STARTTLS -> {
				p.put("mail.smtp.starttls.enable", "true");
				// Without it, a server that does not offer TLS would get the password in clear.
				p.put("mail.smtp.starttls.required", "true");
			}
			case TLS -> p.put("mail.smtp.ssl.enable", "true");
			case NONE -> {
			}
		}
		this.session = Session.getInstance(p);
	}

	@Override
	public void send(OutgoingMail mail) throws MailFailure {
		MimeMessage message;
		try {
			message = message(mail);
		}
		catch (MessagingException | UnsupportedEncodingException ex) {
			throw new MailFailure(MailFailure.Kind.TRY_LATER, "could not build the mail: " + safe(ex.getMessage()));
		}
		Transport transport = connect();
		try {
			transport.sendMessage(message, message.getAllRecipients());
		}
		catch (MessagingException ex) {
			throw failure(ex);
		}
		finally {
			close(transport);
		}
	}

	private Transport connect() throws MailFailure {
		EmailProperties.Smtp smtp = props.smtp();
		Transport transport = null;
		try {
			transport = session.getTransport("smtp");
			if (smtp.signsIn()) {
				transport.connect(smtp.username(), smtp.password());
			}
			else {
				transport.connect();
			}
			return transport;
		}
		catch (MessagingException ex) {
			close(transport);
			throw new MailFailure(MailFailure.Kind.SERVER_UNAVAILABLE, (ex instanceof AuthenticationFailedException
					? "sign-in refused (SMTP_USERNAME, SMTP_PASSWORD): " : "no connection: ") + safe(ex.getMessage()));
		}
	}

	/** By then the server has taken or refused the mail: failing to say goodbye changes nothing. */
	private static void close(Transport transport) {
		if (transport != null) {
			try {
				transport.close();
			}
			catch (MessagingException ex) {
				log.debug("closing the connection to the mail server: {}", safe(ex.getMessage()));
			}
		}
	}

	private MimeMessage message(OutgoingMail mail) throws MessagingException, UnsupportedEncodingException {
		String domain = props.fromAddress().substring(props.fromAddress().lastIndexOf('@') + 1);
		MimeMessage message = new MimeMessage(session) {
			@Override
			protected void updateMessageID() throws MessagingException {
				setHeader("Message-ID", "<" + mail.id() + "@" + domain + ">");
			}
		};
		MimeMessageHelper helper = new MimeMessageHelper(message, MimeMessageHelper.MULTIPART_MODE_MIXED_RELATED,
				StandardCharsets.UTF_8.name());
		helper.setFrom(new InternetAddress(props.fromAddress(), props.fromName(), StandardCharsets.UTF_8.name()));
		if (props.hasReplyTo()) {
			helper.setReplyTo(props.replyTo());
		}
		helper.setTo(mail.to());
		helper.setSubject(mail.subject());
		helper.setText(mail.text(), mail.html());
		// Out-of-office replies are not sent to an automatic mail.
		message.setHeader("Auto-Submitted", "auto-generated");
		message.saveChanges();
		return message;
	}

	/** What the server's answer means. The answers hang on each other as "next" and "cause". */
	static MailFailure failure(MessagingException ex) {
		String detail = safe(ex.getMessage());
		for (Exception e = ex; e != null; e = e instanceof MessagingException m ? m.getNextException() : null) {
			String code = enhancedCode(e.getMessage());
			if (e instanceof SMTPAddressFailedException refused) {
				detail = safe(refused.getMessage());
				if (NO_SUCH_ADDRESS.contains(code)) {
					return new MailFailure(MailFailure.Kind.ADDRESS_REFUSED, detail);
				}
			}
			if (LIMIT_REACHED.equals(code)) {
				return new MailFailure(MailFailure.Kind.SERVER_UNAVAILABLE, "daily limit reached: " + safe(e.getMessage()));
			}
			if (code.startsWith(SERVER_TROUBLE) || (e.getMessage() != null && e.getMessage().startsWith(CLOSING))) {
				return new MailFailure(MailFailure.Kind.SERVER_UNAVAILABLE, safe(e.getMessage()));
			}
			if (e instanceof IOException) {
				return new MailFailure(MailFailure.Kind.SERVER_UNAVAILABLE, "connection lost: " + safe(e.getMessage()));
			}
		}
		return new MailFailure(MailFailure.Kind.TRY_LATER, detail);
	}

	private static String enhancedCode(String answer) {
		Matcher m = ENHANCED_CODE.matcher(answer == null ? "" : answer);
		return m.find() ? m.group(1) : "";
	}

	/** One line, short, without the addresses a server repeats in its answers. */
	private static String safe(String message) {
		if (message == null || message.isBlank()) {
			return "no detail";
		}
		String line = ADDRESS.matcher(message.replaceAll("\\s+", " ").trim()).replaceAll("<address>");
		return line.length() <= 300 ? line : line.substring(0, 300);
	}
}
