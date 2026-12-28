package ma.marocsphere.modules.experiences.services;

import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

import ma.marocsphere.core.common.PublicationStatus;
import ma.marocsphere.core.database.FilterChoices;
import ma.marocsphere.core.database.Transactions;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.core.images.GalleryImage;
import ma.marocsphere.core.images.ImageGallery;
import ma.marocsphere.core.text.NameKey;
import ma.marocsphere.modules.experiences.dto.ExperienceRequest;
import ma.marocsphere.modules.experiences.dto.ExperienceViews;
import ma.marocsphere.modules.experiences.events.ExperienceEvents;
import ma.marocsphere.modules.experiences.models.Experience;
import ma.marocsphere.modules.experiences.models.ExperienceCategory;
import ma.marocsphere.modules.experiences.repositories.ExperienceRepository;
import ma.marocsphere.modules.guides.events.GuideListingChanged;
import ma.marocsphere.modules.guides.models.Guide;
import ma.marocsphere.modules.guides.services.GuideService;
import ma.marocsphere.modules.users.services.UserService;
import org.bson.types.ObjectId;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.TextCriteria;
import org.springframework.data.mongodb.core.query.TextQuery;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.stereotype.Service;

/**
 * Experiences: the guide's own (drafts included, inventory #58, #62–#65), and the marketplace
 * (published ones of listed guides, #60, #78).
 */
@Service
public class ExperienceService {

	private final ExperienceRepository experiences;
	private final GuideService guides;
	private final ImageGallery gallery;
	private final MongoTemplate mongo;
	private final ApplicationEventPublisher events;
	private final Transactions transactions;
	private final Clock clock;

	public ExperienceService(ExperienceRepository experiences, GuideService guides, ImageGallery gallery,
			MongoTemplate mongo, ApplicationEventPublisher events, Transactions transactions,
			Clock clock) {
		this.experiences = experiences;
		this.guides = guides;
		this.gallery = gallery;
		this.mongo = mongo;
		this.events = events;
		this.transactions = transactions;
		this.clock = clock;
	}

	// ── The guide's own ──────────────────────────────────────────────────────

	public Experience create(String userId, ExperienceRequest req) {
		Guide guide = guides.requireOwn(userId);
		Experience experience = new Experience(guide.getId(), guide.isListed());
		apply(experience, req);
		return experiences.insert(experience);
	}

	/** One of my experiences, not deleted; another guide's answers 404, as if it did not exist. */
	public Experience requireOwn(String userId, String experienceId) {
		Guide guide = guides.requireOwn(userId);
		return findById(experienceId)
			.filter(e -> e.getDeletedAt() == null && e.getGuideId().equals(guide.getId()))
			.orElseThrow(ExperienceService::notFound);
	}

	public Page<Experience> ownPage(String userId, PublicationStatus status, Pageable pageable) {
		Criteria criteria = Criteria.where("guideId").is(guides.requireOwn(userId).getId()).and("deletedAt").is(null);
		if (status != null) {
			criteria = criteria.and("status").is(status);
		}
		return page(Query.query(criteria), pageable);
	}

	/** Replaces what the form edits. A published experience must stay publishable (unpublish it first). */
	public Experience update(String userId, String experienceId, ExperienceRequest req) {
		Experience experience = requireOwn(userId, experienceId);
		apply(experience, req);
		if (experience.isPublished()) {
			ExperienceRules.requirePublishable(experience);
		}
		return save(experience);
	}

	public Experience publish(String userId, String experienceId) {
		Experience experience = requireOwn(userId, experienceId);
		if (experience.isHidden()) {
			throw new AppException(ErrorCode.EXPERIENCE_HIDDEN);
		}
		if (experience.isPublished()) {
			return experience;
		}
		ExperienceRules.requirePublishable(experience);
		experience.setStatus(PublicationStatus.PUBLISHED);
		experience.setPublishedAt(Instant.now());
		return save(experience);
	}

	public Experience unpublish(String userId, String experienceId) {
		Experience experience = requireOwn(userId, experienceId);
		if (!experience.isPublished()) {
			return experience;
		}
		experience.setStatus(PublicationStatus.UNPUBLISHED);
		return save(experience);
	}

	/** Soft delete (ADR-001 D-4): bookings and reviews may point at it. Its images are removed. */
	public void delete(String userId, String experienceId) {
		Experience experience = requireOwn(userId, experienceId);
		List<GalleryImage> images = experience.getImages();
		experience.setDeletedAt(Instant.now());
		experience.setImages(List.of());
		save(experience);
		gallery.deleteFiles(images);
	}

	// ── Marketplace ──────────────────────────────────────────────────────────

	/**
	 * {@code city} ignores case and accents ({@code fes} finds {@code Fès}); {@code language} is a
	 * tag the experience is given in; prices are per person, in MAD minor units, inclusive.
	 */
	public record PublicFilter(String q, ExperienceCategory category, String city, String language, String guideId,
			Long minPrice, Long maxPrice) {
	}

	/**
	 * Published experiences of listed guides. {@code q} searches the title and the description
	 * (whole words); with {@code q} and no explicit sort, the best matches come first.
	 */
	public Page<Experience> publicPage(PublicFilter f, Pageable pageable, boolean byRelevance) {
		Criteria criteria = publicCriteria();
		if (f.category() != null) {
			criteria = criteria.and("category").is(f.category());
		}
		if (f.city() != null && !f.city().isBlank()) {
			criteria = criteria.and("cityKey").is(NameKey.of(f.city()));
		}
		if (f.language() != null && !f.language().isBlank()) {
			criteria = criteria.and("languages").is(f.language().trim());
		}
		if (f.guideId() != null) {
			criteria = criteria.and("guideId").is(f.guideId());
		}
		if (f.minPrice() != null || f.maxPrice() != null) {
			Criteria price = criteria.and("pricePerPerson");
			if (f.minPrice() != null) {
				price.gte(f.minPrice());
			}
			if (f.maxPrice() != null) {
				price.lte(f.maxPrice());
			}
		}
		Query query;
		if (f.q() != null && !f.q().isBlank()) {
			TextQuery text = TextQuery.queryText(TextCriteria.forDefaultLanguage().matching(f.q().trim()));
			if (byRelevance) {
				text.sortByScore();
			}
			query = text.addCriteria(criteria);
		}
		else {
			query = Query.query(criteria);
		}
		return page(query, pageable);
	}

	/** What {@link #publicPage} can be filtered by: only values that give a result. */
	public ExperienceViews.Filters publicFilters() {
		return new ExperienceViews.Filters(
				FilterChoices.typed(mongo, Experience.class, publicCriteria(), "city", "cityKey"),
				FilterChoices.of(mongo, Experience.class, publicCriteria(), "languages"),
				FilterChoices.of(mongo, Experience.class, publicCriteria(), "category"));
	}

	/** Those of these experiences that are on the marketplace (favorites, 3.6). */
	public List<Experience> publicByIds(Collection<String> ids) {
		List<String> valid = ids.stream().filter(id -> id != null && ObjectId.isValid(id)).distinct().toList();
		return experiences.findAllById(valid).stream().filter(Experience::isPublic).toList();
	}

	public Experience publicExperience(String id) {
		return findById(id).filter(Experience::isPublic).orElseThrow(ExperienceService::notFound);
	}

	// ── Kept in step with the guide's listing ────────────────────────────────

	/**
	 * Suspending, closing, un-certifying a guide, or the guide switching {@code available} off,
	 * hides all their experiences at once; the reverse shows the published ones again.
	 * {@code version} moves too, so an edit loaded before cannot write the old value back.
	 */
	@EventListener
	public void onGuideListingChanged(GuideListingChanged event) {
		mongo.updateMulti(
				Query.query(Criteria.where("guideId").is(event.guideId()).and("guideListed").ne(event.listed())),
				new Update().set("guideListed", event.listed()).inc("version", 1), Experience.class);
	}

	// ── Kept by bookings ─────────────────────────────────────────────────────

	/**
	 * One more session of it took place (a booking completed, 3.5). {@code version} moves, so an
	 * edit loaded before cannot write the old count back.
	 */
	public void countCompletedBooking(String experienceId) {
		mongo.updateFirst(Query.query(Criteria.where("_id").is(experienceId)),
				new Update().inc("bookingsCount", 1).inc("version", 1), Experience.class);
	}

	// ── Staff (P1.9, D-80) ───────────────────────────────────────────────────

	/** {@code hidden} null: both. Deleted ones are never listed. */
	public record StaffFilter(PublicationStatus status, String guideId, ExperienceCategory category, String q,
			Boolean hidden) {
	}

	/** Every experience that is not deleted, drafts included; {@code q} is a part of the title or the description. */
	public Page<Experience> staffPage(StaffFilter f, Pageable pageable) {
		Criteria criteria = Criteria.where("deletedAt").is(null);
		if (f.status() != null) {
			criteria = criteria.and("status").is(f.status());
		}
		if (f.guideId() != null) {
			criteria = criteria.and("guideId").is(UserService.validId(f.guideId(), "guideId"));
		}
		if (f.category() != null) {
			criteria = criteria.and("category").is(f.category());
		}
		if (f.hidden() != null) {
			criteria = f.hidden() ? criteria.and("hiddenAt").ne(null) : criteria.and("hiddenAt").is(null);
		}
		if (f.q() != null && !f.q().isBlank()) {
			Pattern part = Pattern.compile(Pattern.quote(f.q().trim()), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
			criteria = criteria.orOperator(Criteria.where("title").regex(part), Criteria.where("description").regex(part));
		}
		return page(Query.query(criteria), pageable);
	}

	/** Any experience, deleted ones too: a booking may point at it. */
	public Experience require(String id) {
		return findById(id).orElseThrow(ExperienceService::notFound);
	}

	/**
	 * Takes it off the marketplace at once, published or not, until {@link #unhide}. Again with
	 * another reason replaces the reason. Bookings and payments already started go on.
	 */
	public Experience hide(String staffUserId, String id, String reason) {
		Experience experience = requireNotDeleted(id);
		String why = reason.trim();
		if (why.equals(experience.getHiddenReason())) {
			return experience;
		}
		experience.hide(clock.instant(), why, staffUserId);
		return moderated(experience);
	}

	/** Back to what its guide left: on the marketplace if it is published. */
	public Experience unhide(String id) {
		Experience experience = requireNotDeleted(id);
		if (!experience.isHidden()) {
			return experience;
		}
		experience.unhide();
		return moderated(experience);
	}

	private Experience moderated(Experience experience) {
		try {
			return transactions.write(() -> {
				Experience saved = experiences.save(experience);
				events.publishEvent(new ExperienceEvents.Moderated(saved));
				return saved;
			});
		}
		catch (OptimisticLockingFailureException ex) {
			throw changedMeanwhile();
		}
	}

	private Experience requireNotDeleted(String id) {
		Experience experience = require(id);
		if (experience.getDeletedAt() != null) {
			throw new AppException(ErrorCode.CONFLICT, "Its guide deleted this experience");
		}
		return experience;
	}

	// ── Helpers ──────────────────────────────────────────────────────────────

	public Experience save(Experience experience) {
		try {
			return experiences.save(experience);
		}
		catch (OptimisticLockingFailureException ex) {
			throw changedMeanwhile();
		}
	}

	private static AppException changedMeanwhile() {
		return new AppException(ErrorCode.CONFLICT, "The experience changed meanwhile: reload it and try again");
	}

	/** On the marketplace: published, not deleted, not hidden by staff, its guide listed (lists, statistics). */
	public static Criteria publicCriteria() {
		return Criteria.where("status").is(PublicationStatus.PUBLISHED).and("guideListed").is(true)
			.and("deletedAt").is(null)
			.and("hiddenAt").is(null);
	}

	private Page<Experience> page(Query query, Pageable pageable) {
		Query count = Query.of(query).limit(0).skip(0);
		List<Experience> content = mongo.find(query.with(pageable), Experience.class);
		return PageableExecutionUtils.getPage(content, pageable, () -> mongo.count(count, Experience.class));
	}

	private Optional<Experience> findById(String id) {
		return id == null || !ObjectId.isValid(id) ? Optional.empty() : experiences.findById(id);
	}

	private static void apply(Experience e, ExperienceRequest req) {
		e.setTitle(req.title().trim());
		e.setDescription(ExperienceRules.blankToNull(req.description()));
		e.setCategory(req.category());
		String city = ExperienceRules.blankToNull(req.city());
		e.setCity(city);
		e.setCityKey(city == null ? null : NameKey.of(city));
		e.setMeetingPoint(ExperienceRules.blankToNull(req.meetingPoint()));
		e.setDurationMinutes(req.durationMinutes());
		e.setLanguages(req.languages() == null ? List.of() : req.languages().stream().distinct().toList());
		e.setIncluded(trimmed(req.included()));
		e.setNotIncluded(trimmed(req.notIncluded()));
		e.setProgram(ExperienceRules.blankToNull(req.program()));
		e.setMaxParticipants(req.maxParticipants());
		e.setPricePerPerson(req.pricePerPerson());
		e.setMinNoticeHours(req.minNoticeHours() == null ? ExperienceRules.DEFAULT_NOTICE_HOURS : req.minNoticeHours());
	}

	private static List<String> trimmed(List<String> list) {
		return list == null ? List.of() : list.stream().map(String::trim).toList();
	}

	static AppException notFound() {
		return new AppException(ErrorCode.NOT_FOUND, "Experience not found");
	}
}
