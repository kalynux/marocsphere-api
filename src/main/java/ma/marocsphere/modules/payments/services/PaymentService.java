package ma.marocsphere.modules.payments.services;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.modules.payments.events.PaymentEvents;
import ma.marocsphere.modules.payments.models.Payment;
import ma.marocsphere.modules.payments.models.PaymentStatus;
import ma.marocsphere.modules.payments.providers.PaymentProvider;
import ma.marocsphere.modules.payments.repositories.PaymentRepository;
import org.bson.types.ObjectId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

/**
 * Payments (ADR-002 D-7), for bookings in 3.5. The card is held when the client pays, charged
 * when the provider accepts, released or refunded otherwise. A provider that cannot be reached
 * answers {@code PAYMENT_UNAVAILABLE} and changes nothing here.
 *
 * <p>Whether the client paid arrives through {@link #authorized} / {@link #failed} (a Stripe
 * webhook in 3.12, the fake's confirm endpoint now); both are safe to call twice, as a webhook
 * may be delivered twice. The owner of the payment hears it through {@link PaymentEvents}.
 */
@Service
public class PaymentService {

	private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

	private final PaymentRepository payments;
	private final MongoTemplate mongo;
	private final PaymentProvider provider;
	private final ApplicationEventPublisher events;
	private final Clock clock;

	public PaymentService(PaymentRepository payments, MongoTemplate mongo, PaymentProvider provider,
			ApplicationEventPublisher events, Clock clock) {
		this.payments = payments;
		this.mongo = mongo;
		this.provider = provider;
		this.events = events;
		this.clock = clock;
	}

	/**
	 * A payment waiting for the client, held (manual capture) once paid. The provider gets the
	 * payment's id and purpose as metadata, so a payment found in Stripe's dashboard leads back here.
	 */
	public Payment create(Payment.Purpose purpose, String purposeId, String clientId, long amount, String currency) {
		String paymentId = new ObjectId().toHexString();
		PaymentProvider.Intent intent;
		try {
			intent = provider.createIntent(new PaymentProvider.IntentRequest(amount, currency,
					PaymentProvider.CaptureMethod.MANUAL, purpose.name().toLowerCase() + "-" + purposeId,
					Map.of("paymentId", paymentId, "purpose", purpose.name(), "purposeId", purposeId)));
		}
		catch (RuntimeException ex) {
			throw unavailable("create", purposeId, ex);
		}
		Payment payment = new Payment(purpose, purposeId, clientId, provider.name(), amount, currency);
		payment.setId(paymentId);
		payment.setProviderIntentId(intent.id());
		payment.setClientSecret(intent.clientSecret());
		return payments.insert(payment);
	}

	// ── What the provider tells us ───────────────────────────────────────────

	/** The card is held until {@code captureBefore}. Said twice, the second time changes nothing. */
	public Payment authorized(String providerIntentId, Instant captureBefore) {
		Payment payment = requireByIntent(providerIntentId);
		if (payment.getStatus() != PaymentStatus.REQUIRES_PAYMENT) {
			return payment;
		}
		payment.setStatus(PaymentStatus.AUTHORIZED);
		payment.setCaptureBefore(captureBefore);
		Payment saved = save(payment);
		events.publishEvent(new PaymentEvents.Authorized(saved.getId(), saved.getPurpose(), saved.getPurposeId(),
				captureBefore));
		return saved;
	}

	/** The client did not pay: {@code FAILED} (declined) or {@code CANCELLED} (abandoned). */
	public Payment failed(String providerIntentId, PaymentStatus status, String reason) {
		if (status != PaymentStatus.FAILED && status != PaymentStatus.CANCELLED) {
			throw new IllegalArgumentException("not a failure: " + status);
		}
		Payment payment = requireByIntent(providerIntentId);
		if (payment.getStatus() != PaymentStatus.REQUIRES_PAYMENT) {
			return payment;
		}
		payment.setStatus(status);
		payment.setFailureReason(reason);
		Payment saved = save(payment);
		events.publishEvent(new PaymentEvents.Failed(saved.getId(), saved.getPurpose(), saved.getPurposeId(), status,
				reason));
		return saved;
	}

	// ── What the platform asks ───────────────────────────────────────────────

	/** Charges the held card. Only an {@code AUTHORIZED} payment can be captured. */
	public Payment capture(String paymentId) {
		Payment payment = require(paymentId);
		if (payment.getStatus() == PaymentStatus.CAPTURED) {
			return payment;
		}
		if (payment.getStatus() != PaymentStatus.AUTHORIZED) {
			throw new IllegalStateException("payment " + paymentId + " is " + payment.getStatus() + ", not AUTHORIZED");
		}
		PaymentProvider.Captured captured;
		try {
			captured = provider.capture(payment.getProviderIntentId(), payment.getAmount());
		}
		catch (RuntimeException ex) {
			throw unavailable("capture", paymentId, ex);
		}
		payment.setStatus(PaymentStatus.CAPTURED);
		payment.setAmountCaptured(payment.getAmount());
		payment.setFee(captured.fee());
		return save(payment);
	}

	/**
	 * Gives back what the platform still holds: releases an unpaid or held payment, refunds a
	 * captured one ({@code refundAmount} of it; {@code null} means all that is left). Returns what
	 * was refunded (0 when nothing had been charged).
	 */
	public long release(String paymentId, Long refundAmount, String reason) {
		Payment payment = require(paymentId);
		switch (payment.getStatus()) {
			case REQUIRES_PAYMENT, AUTHORIZED -> {
				try {
					provider.cancel(payment.getProviderIntentId());
				}
				catch (RuntimeException ex) {
					throw unavailable("cancel", paymentId, ex);
				}
				payment.setStatus(PaymentStatus.CANCELLED);
				save(payment);
				return 0;
			}
			case CAPTURED, PARTIALLY_REFUNDED -> {
				long amount = refundAmount == null ? payment.refundable() : Math.min(refundAmount, payment.refundable());
				return amount <= 0 ? 0 : refund(payment, amount, reason);
			}
			default -> {
				return 0;
			}
		}
	}

	private long refund(Payment payment, long amount, String reason) {
		String refundId;
		try {
			refundId = provider.refund(payment.getProviderIntentId(), amount,
					"refund-" + payment.getId() + "-" + payment.getRefunds().size());
		}
		catch (RuntimeException ex) {
			throw unavailable("refund", payment.getId(), ex);
		}
		List<Payment.Refund> refunds = new ArrayList<>(payment.getRefunds());
		refunds.add(new Payment.Refund(refundId, amount, reason, clock.instant()));
		payment.setRefunds(refunds);
		payment.setAmountRefunded(payment.getAmountRefunded() + amount);
		payment.setStatus(payment.refundable() == 0 ? PaymentStatus.REFUNDED : PaymentStatus.PARTIALLY_REFUNDED);
		Payment saved = save(payment);
		refunded(saved, refundId, amount);
		return amount;
	}

	/**
	 * Stripe says {@code totalRefunded} of this payment has been given back (its
	 * {@code charge.refunded} event). A refund the API made is already counted and changes
	 * nothing; one made in Stripe's dashboard is recorded here, so the books and the earnings
	 * follow (D-67).
	 */
	public Payment refundedAtProvider(String providerIntentId, long totalRefunded, String refundId) {
		Payment payment = requireByIntent(providerIntentId);
		long missing = Math.min(totalRefunded, payment.getAmountCaptured()) - payment.getAmountRefunded();
		if (missing <= 0 || !payment.getStatus().isCharged()) {
			return payment;
		}
		List<Payment.Refund> refunds = new ArrayList<>(payment.getRefunds());
		String id = refundId == null ? "provider-" + refunds.size() : refundId;
		refunds.add(new Payment.Refund(id, missing, "Refunded in the payment provider's dashboard", clock.instant()));
		payment.setRefunds(refunds);
		payment.setAmountRefunded(payment.getAmountRefunded() + missing);
		payment.setStatus(payment.refundable() == 0 ? PaymentStatus.REFUNDED : PaymentStatus.PARTIALLY_REFUNDED);
		Payment saved = save(payment);
		log.warn("payment {} refunded {} outside the API ({})", saved.getId(), missing, id);
		refunded(saved, id, missing);
		return saved;
	}

	private void refunded(Payment payment, String refundId, long amount) {
		events.publishEvent(new PaymentEvents.Refunded(payment.getId(), payment.getPurpose(), payment.getPurposeId(),
				refundId, amount, payment.getAmountRefunded()));
	}

	/** The provider's hold on this payment ends then; past it, it can no longer be captured. */
	public Instant captureBefore(String providerIntentId) {
		try {
			return provider.captureBefore(providerIntentId);
		}
		catch (RuntimeException ex) {
			throw unavailable("read", providerIntentId, ex);
		}
	}

	// ── Reading ──────────────────────────────────────────────────────────────

	public Payment require(String paymentId) {
		return find(paymentId).orElseThrow(() -> new AppException(ErrorCode.NOT_FOUND, "Payment not found"));
	}

	/** Every payment, newest first (admin). Each filter is optional. */
	public Page<Payment> page(PaymentStatus status, Payment.Purpose purpose, String purposeId, Pageable pageable) {
		Criteria c = new Criteria();
		if (status != null) {
			c = c.and("status").is(status);
		}
		if (purpose != null) {
			c = c.and("purpose").is(purpose);
		}
		if (purposeId != null && !purposeId.isBlank()) {
			c = c.and("purposeId").is(ObjectId.isValid(purposeId) ? new ObjectId(purposeId) : purposeId);
		}
		Query q = Query.query(c);
		long total = mongo.count(Query.of(q).limit(0).skip(0), Payment.class);
		return new PageImpl<>(mongo.find(q.with(pageable), Payment.class), pageable, total);
	}

	/** The payment of a booking or an order. */
	public Optional<Payment> findByPurpose(Payment.Purpose purpose, String purposeId) {
		return payments.findFirstByPurposeAndPurposeIdOrderByCreatedAtDesc(purpose, purposeId);
	}

	public Optional<Payment> find(String paymentId) {
		return paymentId == null || !ObjectId.isValid(paymentId) ? Optional.empty() : payments.findById(paymentId);
	}

	public Map<String, Payment> findByIds(Collection<String> ids) {
		List<String> valid = ids.stream().filter(id -> id != null && ObjectId.isValid(id)).distinct().toList();
		return payments.findAllById(valid).stream().collect(Collectors.toMap(Payment::getId, Function.identity()));
	}

	/** The payment a client secret belongs to (the fake's confirm endpoint). */
	public Optional<Payment> findByClientSecret(String clientSecret) {
		return clientSecret == null || clientSecret.isBlank() ? Optional.empty()
				: payments.findByClientSecret(clientSecret);
	}

	private Payment requireByIntent(String providerIntentId) {
		return payments.findByProviderIntentId(providerIntentId)
			.orElseThrow(() -> new AppException(ErrorCode.NOT_FOUND, "Payment not found"));
	}

	private Payment save(Payment payment) {
		try {
			return payments.save(payment);
		}
		catch (OptimisticLockingFailureException ex) {
			throw new AppException(ErrorCode.CONFLICT, "The payment changed meanwhile, try again");
		}
	}

	private static AppException unavailable(String action, String id, RuntimeException ex) {
		log.warn("payment provider failed to {} {}: {}", action, id, ex.toString());
		return new AppException(ErrorCode.PAYMENT_UNAVAILABLE);
	}
}
