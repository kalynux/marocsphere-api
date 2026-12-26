package ma.marocsphere.modules.mail.mailers;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * {@code EMAIL_PROVIDER=fake} (D-49, D-79): sends nothing and keeps the last mails in memory. To
 * read mails on a laptop, use the catcher of {@code docker-compose.dev.yml} instead.
 */
@Component
@ConditionalOnProperty(name = "marocsphere.email.provider", havingValue = "fake")
public class FakeMailer implements Mailer {

	private static final Logger log = LoggerFactory.getLogger(FakeMailer.class);

	static final int KEPT = 100;

	private final Deque<OutgoingMail> mails = new ArrayDeque<>();

	@Override
	public synchronized void send(OutgoingMail mail) {
		if (mails.size() == KEPT) {
			mails.removeFirst();
		}
		mails.addLast(mail);
		log.info("mail {} kept, not sent (EMAIL_PROVIDER=fake)", mail.id());
	}

	/** Oldest first. */
	public synchronized List<OutgoingMail> mails() {
		return List.copyOf(mails);
	}

	public synchronized void clear() {
		mails.clear();
	}
}
