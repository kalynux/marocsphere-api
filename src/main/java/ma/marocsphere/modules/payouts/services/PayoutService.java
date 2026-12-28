package ma.marocsphere.modules.payouts.services;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.Optional;
import java.util.Set;

import ma.marocsphere.core.database.Transactions;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.core.jobs.Job;
import ma.marocsphere.core.jobs.JobRuns;
import ma.marocsphere.modules.bookings.models.ProviderType;
import ma.marocsphere.modules.payouts.events.PayoutEvents;
import ma.marocsphere.modules.payouts.models.Earning;
import ma.marocsphere.modules.payouts.models.EarningStatus;
import ma.marocsphere.modules.payouts.models.Payout;
import ma.marocsphere.modules.payouts.models.PayoutAccount;
import ma.marocsphere.modules.payouts.models.PayoutStatus;
import ma.marocsphere.modules.payouts.repositories.PayoutRepository;
import ma.marocsphere.modules.users.services.UserService;
import org.bson.types.ObjectId;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

/**
 * Payouts (3.12, D-67). The team makes the transfer from the bank (no payout provider yet):
 *
 * <ol>
 *   <li>a payout takes every released earning of one artisan or guide not yet taken, in one
 *       currency, when they add up to more than zero and a bank account is known (one by one, or
 *       for everyone due with {@link #run});</li>
 *   <li>the team sends the money, then marks it paid with the bank's reference: its earnings are
 *       {@code PAID};</li>
 *   <li>or marks it failed (a wrong account): its earnings go back to the next payout.</li>
 * </ol>
 *
 * The beneficiary is told at each step (P2.6). Taking the earnings and writing the payout happen in one
 * transaction, so an earning is never in two payouts.
 */
@Service
public class PayoutService {

	private static final String REFERENCE_ALPHABET = "23456789ABCDEFGHJKMNPQRSTVWXYZ";
	private static final SecureRandom RANDOM = new SecureRandom();

	private final PayoutRepository payouts;
	private final MongoTemplate mongo;
	private final EarningService earnings;
	private final PayoutAccountService accounts;
	private final Beneficiaries beneficiaries;
	private final ApplicationEventPublisher events;
	private final Transactions transactions;
	private final JobRuns runs;
	private final Clock clock;

	public PayoutService(PayoutRepository payouts, MongoTemplate mongo, EarningService earnings,
			PayoutAccountService accounts, Beneficiaries beneficiaries, ApplicationEventPublisher events,
			Transactions transactions, JobRuns runs, Clock clock) {
		this.payouts = payouts;
		this.mongo = mongo;
		this.earnings = earnings;
		this.accounts = accounts;
		this.beneficiaries = beneficiaries;
		this.events = events;
		this.transactions = transactions;
		this.runs = runs;
		this.clock = clock;
	}

	/** One beneficiary. 409 {@code PAYOUT_ACCOUNT_MISSING} or {@code PAYOUT_NOTHING_DUE}. */
	public Payout create(ProviderType type, String beneficiaryId, String adminUserId) {
		Beneficiaries.Ref who = beneficiaries.require(type, beneficiaryId);
		PayoutAccount account = accounts.find(type, who.id())
			.orElseThrow(() -> new AppException(ErrorCode.PAYOUT_ACCOUNT_MISSING));
		List<Earning> due = earnings.due(type, who.id());
		if (due.isEmpty()) {
			throw new AppException(ErrorCode.PAYOUT_NOTHING_DUE);
		}
		String currency = due.getFirst().getCurrency();
		List<Earning> taken = due.stream().filter(e -> currency.equals(e.getCurrency())).toList();
		long amount = taken.stream().mapToLong(Earning::getNet).sum();
		if (amount <= 0) {
			throw new AppException(ErrorCode.PAYOUT_NOTHING_DUE, "What is due does not add up to more than zero",
					Map.of("amount", amount));
		}
		Payout p = new Payout();
		p.setId(new ObjectId().toHexString());
		p.setBeneficiaryType(type);
		p.setBeneficiaryId(who.id());
		p.setBeneficiaryUserId(who.userId());
		p.setEarningIds(taken.stream().map(Earning::getId).toList());
		p.setAmount(amount);
		p.setCurrency(currency);
		p.setAccount(account.snapshot());
		p.setCreatedBy(adminUserId);
		for (int attempt = 0;; attempt++) {
			p.setReference(reference());
			try {
				return transactions.write(() -> {
					Query q = Query.query(Criteria.where("_id").in(p.getEarningIds()).and("status")
						.is(EarningStatus.RELEASED).and("payoutId").is(null));
					long locked = mongo.updateMulti(q, lockUpdate(p.getId()), Earning.class).getModifiedCount();
					if (locked != p.getEarningIds().size()) {
						throw new AppException(ErrorCode.CONFLICT, "The earnings changed meanwhile: try again");
					}
					Payout written = payouts.insert(p);
					events.publishEvent(new PayoutEvents.Prepared(written));
					return written;
				});
			}
			catch (DuplicateKeyException ex) {
				if (attempt >= 4) {
					throw ex;
				}
			}
			catch (OptimisticLockingFailureException ex) {
				throw new AppException(ErrorCode.CONFLICT, "The earnings changed meanwhile: try again");
			}
		}
	}

	/** Everyone due with a bank account; the others are listed, with why. */
	public record Run(List<Payout> created, List<Skip> skipped) {
	}

	public record Skip(ProviderType type, String beneficiaryId, String userId, long amount, String reason) {
	}

	public Run run(String adminUserId) {
		Map<String, List<Earning>> byBeneficiary = byBeneficiary(earnings.allDue());
		List<Payout> created = new ArrayList<>();
		List<Skip> skipped = new ArrayList<>();
		for (List<Earning> due : byBeneficiary.values()) {
			Earning first = due.getFirst();
			long amount = due.stream()
				.filter(e -> first.getCurrency().equals(e.getCurrency()))
				.mapToLong(Earning::getNet)
				.sum();
			try {
				created.add(create(first.getBeneficiaryType(), first.getBeneficiaryId(), adminUserId));
			}
			catch (AppException ex) {
				skipped.add(new Skip(first.getBeneficiaryType(), first.getBeneficiaryId(), first.getBeneficiaryUserId(),
						amount, ex.code().name()));
				// No bank account, nothing due: 409, so no failure of the job. Anything else is.
				JobRuns.itemFailed(first.getBeneficiaryType() + " " + first.getBeneficiaryId(), ex);
			}
		}
		if (adminUserId != null) {
			// Staff did the job of the 1st or the 15th: it is no longer late.
			runs.succeeded(Job.PAYOUTS_PREPARE);
		}
		return new Run(created, skipped);
	}

	/** What one artisan or guide is owed now, in the currency their next payout would pay. */
	public record DueLine(ProviderType type, String beneficiaryId, String userId, String currency, long amount,
			int earnings, boolean hasAccount) {
	}

	/** Everyone owed something, largest amount first. */
	public List<DueLine> due() {
		Map<String, List<Earning>> byBeneficiary = byBeneficiary(earnings.allDue());
		Set<String> withAccount = accounts.withAccount(
				byBeneficiary.values().stream().map(l -> l.getFirst().getBeneficiaryId()).toList());
		List<DueLine> out = new ArrayList<>();
		for (List<Earning> due : byBeneficiary.values()) {
			Earning first = due.getFirst();
			List<Earning> same = due.stream().filter(e -> first.getCurrency().equals(e.getCurrency())).toList();
			out.add(new DueLine(first.getBeneficiaryType(), first.getBeneficiaryId(), first.getBeneficiaryUserId(),
					first.getCurrency(), same.stream().mapToLong(Earning::getNet).sum(), same.size(),
					withAccount.contains(first.getBeneficiaryId())));
		}
		out.sort(Comparator.comparingLong(DueLine::amount).reversed());
		return out;
	}

	private static Map<String, List<Earning>> byBeneficiary(List<Earning> due) {
		Map<String, List<Earning>> out = new LinkedHashMap<>();
		for (Earning e : due) {
			out.computeIfAbsent(e.getBeneficiaryType() + ":" + e.getBeneficiaryId(), k -> new ArrayList<>()).add(e);
		}
		return out;
	}

	/** The money was sent. */
	public Payout markPaid(String id, String bankReference, String adminUserId) {
		Payout p = pending(id);
		Instant now = clock.instant();
		p.setStatus(PayoutStatus.PAID);
		p.setBankReference(bankReference.strip());
		p.setPaidAt(now);
		p.setClosedBy(adminUserId);
		return close(() -> {
			Payout written = payouts.save(p);
			mongo.updateMulti(Query.query(Criteria.where("payoutId").is(id)), new Update()
				.set("status", EarningStatus.PAID).set("paidAt", now).set("updatedAt", now).inc("version", 1),
					Earning.class);
			events.publishEvent(new PayoutEvents.Paid(written));
			return written;
		});
	}

	/** The transfer did not go through: its earnings return to the next payout. */
	public Payout markFailed(String id, String reason, String adminUserId) {
		Payout p = pending(id);
		Instant now = clock.instant();
		p.setStatus(PayoutStatus.FAILED);
		p.setFailureReason(reason.strip());
		p.setFailedAt(now);
		p.setClosedBy(adminUserId);
		return close(() -> {
			Payout written = payouts.save(p);
			mongo.updateMulti(Query.query(Criteria.where("payoutId").is(id)),
					new Update().unset("payoutId").set("updatedAt", now).inc("version", 1), Earning.class);
			events.publishEvent(new PayoutEvents.Failed(written));
			return written;
		});
	}

	// ── Reading ──────────────────────────────────────────────────────────────

	public Payout require(String id) {
		return Optional.ofNullable(id)
			.filter(ObjectId::isValid)
			.flatMap(payouts::findById)
			.orElseThrow(() -> new AppException(ErrorCode.NOT_FOUND, "Payout not found"));
	}

	public Page<Payout> page(ProviderType type, String beneficiaryId, PayoutStatus status, Pageable pageable) {
		Criteria c = new Criteria();
		if (type != null) {
			c = c.and("beneficiaryType").is(type);
		}
		if (beneficiaryId != null) {
			c = c.and("beneficiaryId").is(UserService.validId(beneficiaryId, "beneficiaryId"));
		}
		if (status != null) {
			c = c.and("status").is(status);
		}
		Query q = Query.query(c);
		long total = mongo.count(Query.of(q).limit(0).skip(0), Payout.class);
		return new PageImpl<>(mongo.find(q.with(pageable), Payout.class), pageable, total);
	}

	// ── Helpers ──────────────────────────────────────────────────────────────

	private Payout pending(String id) {
		Payout p = require(id);
		if (p.getStatus() != PayoutStatus.PENDING) {
			throw new AppException(ErrorCode.PAYOUT_INVALID_STATUS, "The payout is " + p.getStatus(),
					Map.of("status", p.getStatus().name()));
		}
		return p;
	}

	/** The payout and its earnings, in one transaction. */
	private Payout close(Supplier<Payout> change) {
		try {
			return transactions.write(change);
		}
		catch (OptimisticLockingFailureException ex) {
			throw new AppException(ErrorCode.CONFLICT, "The payout changed meanwhile: reload it and try again");
		}
	}

	private static Update lockUpdate(String payoutId) {
		return new Update().set("payoutId", new ObjectId(payoutId)).inc("version", 1);
	}

	/** {@code MS-P-} and 6 characters that cannot be misread (no 0/O, 1/I/L, U). */
	static String reference() {
		StringBuilder sb = new StringBuilder("MS-P-");
		for (int i = 0; i < 6; i++) {
			sb.append(REFERENCE_ALPHABET.charAt(RANDOM.nextInt(REFERENCE_ALPHABET.length())));
		}
		return sb.toString();
	}
}
