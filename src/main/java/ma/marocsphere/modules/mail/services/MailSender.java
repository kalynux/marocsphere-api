package ma.marocsphere.modules.mail.services;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import ma.marocsphere.config.AppProperties;
import ma.marocsphere.config.EmailProperties;
import ma.marocsphere.modules.mail.mailers.MailFailure;
import ma.marocsphere.modules.mail.mailers.Mailer;
import ma.marocsphere.modules.mail.mailers.OutgoingMail;
import ma.marocsphere.modules.mail.models.MailStatus;
import ma.marocsphere.modules.mail.models.OutboxMail;
import ma.marocsphere.modules.users.models.UndeliverableReason;
import ma.marocsphere.modules.users.services.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

/**
 * Sends what waits in the outbox (D-79). A mail is taken for {@link #LEASE} by one atomic update, so two
 * copies of the API never send it at the same time, and a mail whose sender stopped half-way is
 * taken again afterwards. The logs name a mail by its id, never by its address.
 */
@Service
public class MailSender {

	private static final Logger log = LoggerFactory.getLogger(MailSender.class);

	/** After a refusal of the mail itself: about a day in all, then it is given up. */
	static final List<Duration> RETRY_AFTER = List.of(Duration.ofMinutes(1), Duration.ofMinutes(5),
			Duration.ofMinutes(15), Duration.ofHours(1), Duration.ofHours(3), Duration.ofHours(6), Duration.ofHours(12));

	/** How long a mail stays with the sender that took it. */
	static final Duration LEASE = Duration.ofMinutes(30);

	/** After the server refused a connection or a sign-in: insisting could get the account blocked. */
	static final Duration PAUSE = Duration.ofMinutes(5);

	/** At most this many mails, and about this long, per round: well within the lease and the job's lock. */
	static final int BATCH = 50;

	static final Duration ROUND = Duration.ofMinutes(5);

	/**
	 * A mail waits for a server that takes none (away, sign-in refused, daily limit) without using up its
	 * attempts, but not longer than this after it was written: older news helps nobody.
	 */
	static final Duration LONGEST_WAIT = Duration.ofDays(2);

	private final MongoTemplate mongo;
	private final Mailer mailer;
	private final UserService users;
	private final AppProperties app;
	private final EmailProperties props;

	private volatile Instant pausedUntil = Instant.MIN;

	public MailSender(MongoTemplate mongo, Mailer mailer, UserService users, AppProperties app, EmailProperties props) {
		this.mongo = mongo;
		this.mailer = mailer;
		this.users = users;
		this.app = app;
		this.props = props;
	}

	/**
	 * One round: every mail that is due, oldest first. The clock is read again for each mail, unlike in
	 * the other jobs: a round can last, and a link may expire meanwhile.
	 *
	 * @return how many were sent
	 */
	public int sendDue(Clock clock) {
		Instant start = clock.instant();
		if (start.isBefore(pausedUntil)) {
			return 0;
		}
		int sent = 0;
		for (int i = 0; i < BATCH; i++) {
			Instant now = clock.instant();
			if (now.isAfter(start.plus(ROUND))) {
				break;
			}
			Optional<OutboxMail> mail = take(new Criteria(), now);
			if (mail.isEmpty()) {
				break;
			}
			Result result = send(mail.get(), now);
			if (result.status() == MailStatus.SENT) {
				sent++;
			}
			if (result.serverUnavailable()) {
				pausedUntil = now.plus(PAUSE);
				break;
			}
		}
		return sent;
	}

	/** Sends the due mails of one event now (the {@code mail test} command). */
	public void sendEvent(String eventKey, Instant now) {
		Optional<OutboxMail> mail = take(Criteria.where("eventKey").is(eventKey), now);
		while (mail.isPresent()) {
			send(mail.get(), now);
			mail = take(Criteria.where("eventKey").is(eventKey), now);
		}
	}

	private Optional<OutboxMail> take(Criteria which, Instant now) {
		Query query = Query.query(which.and("status").is(MailStatus.PENDING).and("nextAttemptAt").lte(now))
			.with(Sort.by("nextAttemptAt"));
		Update update = new Update().inc("attempts", 1).set("nextAttemptAt", now.plus(LEASE));
		return Optional.ofNullable(mongo.findAndModify(query, update, FindAndModifyOptions.options().returnNew(true),
				OutboxMail.class));
	}

	private record Result(MailStatus status, boolean serverUnavailable) {
	}

	private Result send(OutboxMail mail, Instant now) {
		if (mail.getExpiresAt() != null && !now.isBefore(mail.getExpiresAt())) {
			log.warn("mail {} ({}): not sent in time, dropped", mail.getId(), mail.getTemplate());
			return finish(mail, MailStatus.EXPIRED, null, now);
		}
		if (users.isEmailUndeliverable(mail.getRecipient())) {
			log.info("mail {} ({}): address marked undeliverable, not sent", mail.getId(), mail.getTemplate());
			return finish(mail, MailStatus.SUPPRESSED, null, now);
		}
		if (!mayLeave(mail.getRecipient())) {
			log.info("mail {} ({}): address not in EMAIL_ALLOW_LIST, kept", mail.getId(), mail.getTemplate());
			return finish(mail, MailStatus.HELD, null, now);
		}
		try {
			mailer.send(new OutgoingMail(mail.getId(), mail.getRecipient(), mail.getSubject(), mail.getHtml(),
					mail.getText()));
		}
		catch (MailFailure failure) {
			return failed(mail, failure, now);
		}
		catch (RuntimeException ex) {
			log.error("mail {} ({}): unexpected error", mail.getId(), mail.getTemplate(), withoutMessage(ex));
			return failed(mail, new MailFailure(MailFailure.Kind.TRY_LATER, ex.getClass().getSimpleName()), now);
		}
		// Outside the try: the mail has left, so a database that fails here must not have it sent again at once.
		return finish(mail, MailStatus.SENT, null, now);
	}

	/** Where it happened, without what it says: the message may hold an address. */
	private static Exception withoutMessage(RuntimeException ex) {
		Exception safe = new Exception(ex.getClass().getName());
		safe.setStackTrace(ex.getStackTrace());
		return safe;
	}

	private Result failed(OutboxMail mail, MailFailure failure, Instant now) {
		if (failure.kind() == MailFailure.Kind.ADDRESS_REFUSED) {
			users.markEmailUndeliverable(mail.getRecipient(), UndeliverableReason.ADDRESS_REFUSED, now);
			log.warn("mail {} ({}): the address does not exist, marked undeliverable: {}", mail.getId(),
					mail.getTemplate(), failure.getMessage());
			return finish(mail, MailStatus.FAILED, failure.getMessage(), now);
		}
		boolean serverUnavailable = failure.kind() == MailFailure.Kind.SERVER_UNAVAILABLE;
		boolean giveUp = serverUnavailable ? now.isAfter(mail.getCreatedAt().plus(LONGEST_WAIT))
				: mail.getAttempts() > RETRY_AFTER.size();
		if (giveUp) {
			log.error("mail {} ({}): given up, written at {}: {}", mail.getId(), mail.getTemplate(),
					mail.getCreatedAt(), failure.getMessage());
			finish(mail, MailStatus.FAILED, failure.getMessage(), now);
			return new Result(MailStatus.FAILED, serverUnavailable);
		}
		Instant next = now.plus(serverUnavailable ? PAUSE : RETRY_AFTER.get(mail.getAttempts() - 1));
		log.warn("mail {} ({}): not sent, next attempt at {}: {}", mail.getId(), mail.getTemplate(), next,
				failure.getMessage());
		Update update = Update.update("nextAttemptAt", next).set("lastError", failure.getMessage());
		if (serverUnavailable) {
			update.inc("attempts", -1);
		}
		mongo.updateFirst(taken(mail), update, OutboxMail.class);
		return new Result(MailStatus.PENDING, serverUnavailable);
	}

	/** The end of a mail. Its words are erased, unless it is held to be read. */
	private Result finish(OutboxMail mail, MailStatus status, String error, Instant now) {
		Update update = Update.update("status", status).set("finishedAt", now).unset("nextAttemptAt");
		if (error == null) {
			update.unset("lastError");
		}
		else {
			update.set("lastError", error);
		}
		if (status != MailStatus.HELD) {
			update.unset("subject").unset("html").unset("text");
		}
		mongo.updateFirst(taken(mail), update, OutboxMail.class);
		return new Result(status, false);
	}

	/** The mail as this sender took it: another one may have taken it since, after the lease. */
	private static Query taken(OutboxMail mail) {
		return Query.query(Criteria.where("_id").is(mail.getId()).and("status").is(MailStatus.PENDING).and("attempts")
			.is(mail.getAttempts()));
	}

	/**
	 * Production writes to everyone. A preview is public, so it writes only to the list; elsewhere the
	 * list applies when there is one.
	 */
	private boolean mayLeave(String address) {
		if (app.isProduction() || (!app.isHosted() && props.allowList().isEmpty())) {
			return true;
		}
		return props.allows(address);
	}
}
