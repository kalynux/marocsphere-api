package ma.marocsphere.modules.mail.models;

import java.time.Instant;

import ma.marocsphere.core.database.Collections;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * One mail to one person (launch plan P1.1, D-79). Written with the change that causes it, sent by
 * the job. {@code (eventKey, recipient)} is unique (M0015), so an event told twice sends one mail.
 *
 * <p>The subject and the text are erased as soon as the mail is sent or given up: they hold
 * personal data, and some hold a link that opens an account. What is left (who, which mail, when,
 * how it ended) is deleted 90 days after {@code finishedAt}, or when the account closes.
 *
 * <p>No setters and no auditing: it is written by atomic updates only ({@code MailService},
 * {@code MailSender}), never saved whole.
 */
@Document(Collections.MAIL_OUTBOX)
public class OutboxMail {

	@Id
	private String id;

	/** What happened, and to what: {@code order-shipped:<order id>}. Ids only, no personal data. */
	private String eventKey;

	/** The address, lowercase. */
	private String recipient;

	/** The account written to, null when the address belongs to none. */
	@Field(targetType = FieldType.OBJECT_ID)
	private String recipientUserId;

	private MailTemplate template;

	private MailLanguage language;

	private String subject;

	private String html;

	private String text;

	private MailStatus status;

	private int attempts;

	/** When the job may take it; while it is being sent, when another attempt may start. */
	private Instant nextAttemptAt;

	/** Past it the mail is no longer sent; null when it is always useful. */
	private Instant expiresAt;

	/** Why the last attempt failed, without any address. */
	private String lastError;

	private Instant createdAt;

	private Instant finishedAt;

	public String getId() {
		return id;
	}

	public String getEventKey() {
		return eventKey;
	}

	public String getRecipient() {
		return recipient;
	}

	public String getRecipientUserId() {
		return recipientUserId;
	}

	public MailTemplate getTemplate() {
		return template;
	}

	public MailLanguage getLanguage() {
		return language;
	}

	public String getSubject() {
		return subject;
	}

	public String getHtml() {
		return html;
	}

	public String getText() {
		return text;
	}

	public MailStatus getStatus() {
		return status;
	}

	public int getAttempts() {
		return attempts;
	}

	public Instant getNextAttemptAt() {
		return nextAttemptAt;
	}

	public Instant getExpiresAt() {
		return expiresAt;
	}

	public String getLastError() {
		return lastError;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getFinishedAt() {
		return finishedAt;
	}
}
