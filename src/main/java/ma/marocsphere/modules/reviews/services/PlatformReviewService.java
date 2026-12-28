package ma.marocsphere.modules.reviews.services;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.modules.clients.services.ClientService;
import ma.marocsphere.modules.reviews.dto.PlatformReviewDtos;
import ma.marocsphere.modules.reviews.models.PlatformReview;
import ma.marocsphere.modules.reviews.repositories.PlatformReviewRepository;
import ma.marocsphere.modules.users.events.AccountEnabledChanged;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.models.UserStatus;
import ma.marocsphere.modules.users.services.UserService;
import org.bson.types.ObjectId;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

/**
 * Reviews of MarocSphere itself (3.6): clients, artisans and guides write one each; the site shows
 * it once an admin approves it. Editing sends it back to moderation. Closing the account deletes it.
 */
@Service
public class PlatformReviewService {

	/** Who may review the platform: the roles with a dashboard of their own on the site. */
	static final Set<Role> AUTHORS = Set.of(Role.CLIENT, Role.ARTISAN, Role.GUIDE);

	private final PlatformReviewRepository repository;
	private final UserService users;
	private final ClientService clients;
	private final Clock clock;

	public PlatformReviewService(PlatformReviewRepository repository, UserService users, ClientService clients,
			Clock clock) {
		this.repository = repository;
		this.users = users;
		this.clients = clients;
		this.clock = clock;
	}

	// ── The author ───────────────────────────────────────────────────────────

	public Optional<PlatformReview> own(String userId) {
		return repository.findByUserId(userId);
	}

	/** {@code created} false: the earlier one was replaced (and is pending again). */
	public record Written(PlatformReview review, boolean created) {
	}

	public Written write(String userId, PlatformReviewDtos.WriteRequest req) {
		User user = users.requireById(userId);
		if (!AUTHORS.contains(user.getRole())) {
			throw new AppException(ErrorCode.AUTH_FORBIDDEN, "Only clients, artisans and guides review the platform");
		}
		Optional<PlatformReview> existing = repository.findByUserId(userId);
		PlatformReview review = existing.orElseGet(() -> new PlatformReview(userId));
		review.write(user.getRole(), req.rating(), req.comment().trim());
		return new Written(save(review), existing.isEmpty());
	}

	public void deleteOwn(String userId) {
		PlatformReview review = repository.findByUserId(userId)
			.orElseThrow(PlatformReviewService::notFound);
		remove(review);
	}

	// ── The site ─────────────────────────────────────────────────────────────

	public Page<PlatformReview> approved(Pageable pageable) {
		return repository.findByStatus(PlatformReview.Status.APPROVED, pageable);
	}

	// ── Admin ────────────────────────────────────────────────────────────────

	public Page<PlatformReview> adminPage(PlatformReview.Status status, Pageable pageable) {
		return status == null ? repository.findAll(pageable) : repository.findByStatus(status, pageable);
	}

	public PlatformReview require(String id) {
		return (id == null || !ObjectId.isValid(id) ? Optional.<PlatformReview>empty() : repository.findById(id))
			.orElseThrow(PlatformReviewService::notFound);
	}

	public PlatformReview approve(String adminUserId, String id) {
		PlatformReview review = require(id);
		review.moderate(PlatformReview.Status.APPROVED, clock.instant(), adminUserId, null);
		return save(review);
	}

	/** {@code reason} is optional; the author reads it. */
	public PlatformReview reject(String adminUserId, String id, String reason) {
		PlatformReview review = require(id);
		review.moderate(PlatformReview.Status.REJECTED, clock.instant(), adminUserId,
				reason == null || reason.isBlank() ? null : reason.trim());
		return save(review);
	}

	public void delete(String id) {
		remove(require(id));
	}

	// ── Views ────────────────────────────────────────────────────────────────

	public List<PlatformReviewDtos.PublicView> publics(List<PlatformReview> list) {
		Map<String, User> people = users.findByIds(list.stream().map(PlatformReview::getUserId).toList());
		return list.stream()
			.map(r -> new PlatformReviewDtos.PublicView(r.getId(), r.getRating(), r.getComment(),
					ReviewViewer.shortName(people.get(r.getUserId())), r.getRole(), r.getCreatedAt()))
			.toList();
	}

	public static PlatformReviewDtos.OwnView ownView(PlatformReview r) {
		return new PlatformReviewDtos.OwnView(r.getId(), r.getRating(), r.getComment(), r.getStatus(),
				r.getRejectionReason(), r.getCreatedAt(), r.getUpdatedAt());
	}

	public PlatformReviewDtos.AdminView admin(PlatformReview r) {
		return admins(List.of(r)).getFirst();
	}

	public List<PlatformReviewDtos.AdminView> admins(List<PlatformReview> list) {
		Map<String, User> people = users.findByIds(list.stream().map(PlatformReview::getUserId).toList());
		return list.stream().map(r -> {
			User u = people.get(r.getUserId());
			return new PlatformReviewDtos.AdminView(r.getId(), r.getUserId(), ReviewViewer.fullName(u),
					u == null ? null : u.getEmail(), r.getRole(), r.getRating(), r.getComment(), r.getStatus(),
					r.getModeratedAt(), r.getModeratedBy(), r.getRejectionReason(), r.getCreatedAt(), r.getUpdatedAt());
		}).toList();
	}

	// ── Closed accounts ──────────────────────────────────────────────────────

	/** A closed account's testimonial goes: it was the person's words under their name. */
	@EventListener
	public void onAccountEnabledChanged(AccountEnabledChanged event) {
		if (!event.enabled() && users.findById(event.userId()).map(User::getStatus).orElse(null) == UserStatus.CLOSED) {
			repository.deleteByUserId(event.userId());
		}
	}

	/**
	 * Counts as "later" (D-89): a client whose review goes is not asked for another one at once. The date is
	 * written first: if the deletion then fails, the review is still there and nobody is asked anyway.
	 */
	private void remove(PlatformReview review) {
		clients.putOffPlatformReview(review.getUserId(), clock.instant());
		repository.delete(review);
	}

	private PlatformReview save(PlatformReview review) {
		try {
			return repository.save(review);
		}
		catch (OptimisticLockingFailureException | DuplicateKeyException ex) {
			throw new AppException(ErrorCode.CONFLICT, "The review changed meanwhile: reload it and try again");
		}
	}

	static AppException notFound() {
		return new AppException(ErrorCode.NOT_FOUND, "Review not found");
	}
}
