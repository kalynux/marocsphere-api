package ma.marocsphere.modules.payments.models;

import java.time.Instant;

import ma.marocsphere.core.database.Collections;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * One Stripe webhook event, stored the first time it arrives (ADR-002 D-7). {@code id} is
 * Stripe's event id, so a second delivery finds it. {@code PROCESSED} ones are skipped;
 * {@code RECEIVED} ones (the first try failed) are handled again, which is safe: every handler
 * changes nothing the second time. Deleted after 45 days (TTL on {@code receivedAt}).
 */
@Document(Collections.PAYMENT_WEBHOOK_EVENTS)
public class WebhookEvent {

	public enum Status {
		RECEIVED, PROCESSED
	}

	@Id
	private String id;

	private String type;

	private Status status = Status.RECEIVED;

	/** What the handler did: {@code PROCESSED} or {@code IGNORED} (not ours, or not a type we use). */
	private String outcome;

	private Instant receivedAt;

	private Instant processedAt;

	public WebhookEvent() {
	}

	public WebhookEvent(String id, String type, Instant receivedAt) {
		this.id = id;
		this.type = type;
		this.receivedAt = receivedAt;
	}

	public String getId() {
		return id;
	}

	public String getType() {
		return type;
	}

	public Status getStatus() {
		return status;
	}

	public String getOutcome() {
		return outcome;
	}

	public Instant getReceivedAt() {
		return receivedAt;
	}

	public Instant getProcessedAt() {
		return processedAt;
	}

	public void processed(String outcome, Instant at) {
		this.status = Status.PROCESSED;
		this.outcome = outcome;
		this.processedAt = at;
	}
}
