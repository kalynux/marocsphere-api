package ma.marocsphere.modules.reviews.services;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.database.Transactions;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.modules.artisans.services.ArtisanService;
import ma.marocsphere.modules.bookings.models.ProviderType;
import ma.marocsphere.modules.bookings.services.ReservationService;
import ma.marocsphere.modules.clients.services.ClientService;
import ma.marocsphere.modules.guides.services.GuideService;
import ma.marocsphere.modules.orders.services.OrderService;
import ma.marocsphere.modules.reviews.dto.ReviewDtos;
import ma.marocsphere.modules.reviews.events.ReviewEvents;
import ma.marocsphere.modules.reviews.models.Review;
import ma.marocsphere.modules.reviews.repositories.ReviewRepository;
import ma.marocsphere.modules.users.services.UserService;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Reviews of artisans and guides (3.6, D-56):
 * <ul>
 *   <li>Only a client with a completed booking of that artisan or guide can review them; a
 *       no-show or a cancelled booking does not count. Delivered orders will count too (3.12).</li>
 *   <li>One review per client and provider: writing again replaces it.</li>
 *   <li>The provider's {@code ratingAverage} / {@code ratingCount} are recomputed from the visible
 *       reviews after every change. Experiences and products have no rating.</li>
 *   <li>An admin can hide a review (it stops counting) and show it again.</li>
 * </ul>
 */
@Service
public class ReviewService {

	private final ReviewRepository repository;
	private final MongoTemplate mongo;
	private final ClientService clients;
	private final ArtisanService artisans;
	private final GuideService guides;
	private final ReservationService reservations;
	private final OrderService orders;
	private final ApplicationEventPublisher events;
	private final Transactions transactions;
	private final Clock clock;

	public ReviewService(ReviewRepository repository, MongoTemplate mongo, ClientService clients,
			ArtisanService artisans, GuideService guides, ReservationService reservations, OrderService orders,
			ApplicationEventPublisher events, Transactions transactions, Clock clock) {
		this.repository = repository;
		this.mongo = mongo;
		this.clients = clients;
		this.artisans = artisans;
		this.guides = guides;
		this.reservations = reservations;
		this.orders = orders;
		this.events = events;
		this.transactions = transactions;
		this.clock = clock;
	}

	// ── The client ───────────────────────────────────────────────────────────

	/** {@code created} false: the client's earlier review was replaced. */
	public record Written(Review review, boolean created) {
	}

	public Written write(String userId, ReviewDtos.WriteRequest req) {
		String clientId = clients.requireOwn(userId).getId();
		ProviderType type = req.targetType();
		String targetId = UserService.validId(req.targetId(), "targetId");
		String targetUserId = targetUserId(type, targetId);
		if (!reservations.hasCompleted(clientId, type, targetId)
				&& !(type == ProviderType.ARTISAN && orders.hasDelivered(clientId, targetId))) {
			throw new AppException(ErrorCode.REVIEW_NOT_ALLOWED, "You can review this " + type.name().toLowerCase()
					+ " after a completed booking with them" + (type == ProviderType.ARTISAN ? " or a delivered order" : ""));
		}
		Optional<Review> existing = repository.findByClientIdAndTargetTypeAndTargetId(clientId, type, targetId);
		Review review = existing.orElseGet(() -> new Review(clientId, userId, type, targetId, targetUserId));
		review.setRating(req.rating());
		review.setComment(blankToNull(req.comment()));
		Review saved = existing.isPresent() ? save(review) : insert(review);
		refreshRating(type, targetId);
		return new Written(saved, existing.isEmpty());
	}

	/** {@code type} and {@code targetId} go together: the client's review of that artisan or guide, if any. */
	public Page<Review> clientPage(String userId, ProviderType type, String targetId, Pageable pageable) {
		Criteria mine = Criteria.where("clientId").is(clients.requireOwn(userId).getId());
		if (type == null && targetId == null) {
			return page(mine, pageable);
		}
		if (type == null) {
			throw UserService.invalidField("targetType", "targetType goes with targetId (ARTISAN or GUIDE)");
		}
		if (targetId == null) {
			throw UserService.invalidField("targetId", "targetId goes with targetType");
		}
		return page(mine.and("targetType").is(type).and("targetId").is(UserService.validId(targetId, "targetId")),
				pageable);
	}

	/**
	 * The artisans and guides the client had a completed booking with, or received an order from
	 * (3.13), and has not reviewed yet; the most recent first. {@code lastEndAt}: when the last
	 * session ended or the last order was delivered.
	 */
	public List<ReservationService.CompletedWith> toWrite(String userId) {
		String clientId = clients.requireOwn(userId).getId();
		Set<String> reviewed = repository.findByClientId(clientId)
			.stream()
			.map(r -> key(r.getTargetType(), r.getTargetId()))
			.collect(Collectors.toSet());
		Map<String, ReservationService.CompletedWith> latest = new HashMap<>();
		List<ReservationService.CompletedWith> all = new ArrayList<>(reservations.completedProviders(clientId));
		orders.deliveredFrom(clientId)
			.forEach(d -> all.add(new ReservationService.CompletedWith(ProviderType.ARTISAN, d.artisanId(),
					d.lastDeliveredAt())));
		for (ReservationService.CompletedWith c : all) {
			latest.merge(key(c.providerType(), c.providerId()), c,
					(a, b) -> b.lastEndAt() != null && (a.lastEndAt() == null || b.lastEndAt().isAfter(a.lastEndAt())) ? b : a);
		}
		return latest.values()
			.stream()
			.filter(c -> !reviewed.contains(key(c.providerType(), c.providerId())))
			.sorted(Comparator.comparing(ReservationService.CompletedWith::lastEndAt,
					Comparator.nullsLast(Comparator.reverseOrder())))
			.toList();
	}

	/** The client may delete their review; they can write a new one later. */
	public void delete(String userId, String id) {
		String clientId = clients.requireOwn(userId).getId();
		Review review = find(id).filter(r -> r.getClientId().equals(clientId)).orElseThrow(ReviewService::notFound);
		repository.delete(review);
		refreshRating(review.getTargetType(), review.getTargetId());
	}

	// ── The provider and the public ──────────────────────────────────────────

	/** The visible reviews of the signed-in artisan or guide, even while they are not listed. */
	public Page<Review> providerPage(ProviderType type, String userId, Pageable pageable) {
		String providerId = switch (type) {
			case ARTISAN -> artisans.requireOwn(userId).getId();
			case GUIDE -> guides.requireOwn(userId).getId();
		};
		return page(visible(type, providerId), pageable);
	}

	/** The visible reviews of an artisan or guide on the marketplace; 404 when they are not on it. */
	public Page<Review> publicPage(ProviderType type, String id, Pageable pageable) {
		switch (type) {
			case ARTISAN -> artisans.publicProfile(id);
			case GUIDE -> guides.requireListed(id);
		}
		return page(visible(type, id), pageable);
	}

	// ── Admin ────────────────────────────────────────────────────────────────

	/** {@code hidden} null: both. */
	public record Filter(ProviderType targetType, String targetId, String clientId, Boolean hidden, Integer rating) {
	}

	public Page<Review> adminPage(Filter f, Pageable pageable) {
		Criteria c = new Criteria();
		if (f.targetType() != null) {
			c = c.and("targetType").is(f.targetType());
		}
		if (f.targetId() != null) {
			c = c.and("targetId").is(UserService.validId(f.targetId(), "targetId"));
		}
		if (f.clientId() != null) {
			c = c.and("clientId").is(UserService.validId(f.clientId(), "clientId"));
		}
		if (f.hidden() != null) {
			c = f.hidden() ? c.and("hiddenAt").ne(null) : c.and("hiddenAt").is(null);
		}
		if (f.rating() != null) {
			if (f.rating() < 1 || f.rating() > 5) {
				throw UserService.invalidField("rating", "rating is 1 to 5");
			}
			c = c.and("rating").is(f.rating());
		}
		return page(c, pageable);
	}

	public Review require(String id) {
		return find(id).orElseThrow(ReviewService::notFound);
	}

	/** Hides it from everyone but its author and admins; it stops counting in the rating. */
	public Review hide(String adminUserId, String id, String reason) {
		String why = blankToNull(reason);
		if (why == null) {
			throw UserService.invalidField("reason", "Say why: the author reads it");
		}
		Review review = require(id);
		review.hide(clock.instant(), why, adminUserId);
		Review saved = save(review);
		if (TransactionSynchronizationManager.isActualTransactionActive()) {
			// A decision about a report (P3.4): until it is committed, a review written meanwhile would still count this one.
			TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
				@Override
				public void afterCommit() {
					refreshRating(saved.getTargetType(), saved.getTargetId());
				}
			});
		}
		else {
			refreshRating(saved.getTargetType(), saved.getTargetId());
		}
		return saved;
	}

	public Review unhide(String id) {
		Review review = require(id);
		if (!review.isHidden()) {
			return review;
		}
		review.unhide();
		Review saved = save(review);
		refreshRating(saved.getTargetType(), saved.getTargetId());
		return saved;
	}

	// ── Helpers ──────────────────────────────────────────────────────────────

	/**
	 * Recomputes the provider's rating from its visible reviews, rounded to one decimal. Two
	 * changes at once both recompute; each reads what is saved, so the last one is right.
	 */
	void refreshRating(ProviderType type, String targetId) {
		Aggregation aggregation = Aggregation.newAggregation(
				Aggregation.match(Criteria.where("targetType").is(type.name())
					.and("targetId").is(new ObjectId(targetId))
					.and("hiddenAt").is(null)),
				Aggregation.group().avg("rating").as("average").count().as("count"));
		Document result = mongo.aggregate(aggregation, Collections.REVIEWS, Document.class).getUniqueMappedResult();
		double average = 0;
		int count = 0;
		if (result != null) {
			average = Math.round(((Number) result.get("average")).doubleValue() * 10) / 10.0;
			count = ((Number) result.get("count")).intValue();
		}
		switch (type) {
			case ARTISAN -> artisans.setRating(targetId, average, count);
			case GUIDE -> guides.setRating(targetId, average, count);
		}
	}

	/** {@code sort}: {@code newest} (default), {@code rating_desc} or {@code rating_asc}. */
	public static Sort sort(String sort) {
		if (sort == null || sort.isBlank() || sort.equals("newest")) {
			return Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));
		}
		return switch (sort) {
			case "rating_desc" -> Sort.by(Sort.Order.desc("rating"), Sort.Order.desc("createdAt"));
			case "rating_asc" -> Sort.by(Sort.Order.asc("rating"), Sort.Order.desc("createdAt"));
			default -> throw UserService.invalidField("sort", "sort is newest, rating_desc or rating_asc");
		};
	}

	private String targetUserId(ProviderType type, String targetId) {
		return switch (type) {
			case ARTISAN -> artisans.require(targetId).getUserId();
			case GUIDE -> guides.require(targetId).getUserId();
		};
	}

	private static Criteria visible(ProviderType type, String providerId) {
		return Criteria.where("targetType").is(type).and("targetId").is(providerId).and("hiddenAt").is(null);
	}

	private Page<Review> page(Criteria criteria, Pageable pageable) {
		Query query = Query.query(criteria);
		Query count = Query.of(query).limit(0).skip(0);
		List<Review> content = mongo.find(query.with(pageable), Review.class);
		return PageableExecutionUtils.getPage(content, pageable, () -> mongo.count(count, Review.class));
	}

	/** The client's first review of them: saved and told in one transaction. */
	private Review insert(Review review) {
		try {
			return transactions.write(() -> {
				Review saved = repository.save(review);
				events.publishEvent(new ReviewEvents.Received(saved));
				return saved;
			});
		}
		catch (OptimisticLockingFailureException | DuplicateKeyException ex) {
			throw changedMeanwhile();
		}
	}

	private Review save(Review review) {
		try {
			return repository.save(review);
		}
		catch (OptimisticLockingFailureException | DuplicateKeyException ex) {
			throw changedMeanwhile();
		}
	}

	private static AppException changedMeanwhile() {
		return new AppException(ErrorCode.CONFLICT, "The review changed meanwhile: reload it and try again");
	}

	public Optional<Review> find(String id) {
		return id == null || !ObjectId.isValid(id) ? Optional.empty() : repository.findById(id);
	}

	private static String key(ProviderType type, String id) {
		return type + ":" + id;
	}

	private static String blankToNull(String s) {
		return s == null || s.isBlank() ? null : s.trim();
	}

	static AppException notFound() {
		return new AppException(ErrorCode.NOT_FOUND, "Review not found");
	}
}
