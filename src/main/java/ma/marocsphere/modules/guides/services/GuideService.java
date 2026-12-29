package ma.marocsphere.modules.guides.services;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.common.VisitPoint;
import ma.marocsphere.core.common.VisitPointRequest;
import ma.marocsphere.core.database.FilterChoices;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.core.text.NameKey;
import ma.marocsphere.modules.dmcs.services.DmcService;
import ma.marocsphere.modules.guides.dto.GuideDtos;
import ma.marocsphere.modules.guides.dto.GuideDtos.GuideResponse;
import ma.marocsphere.modules.guides.dto.GuideDtos.PublicGuideResponse;
import ma.marocsphere.modules.guides.models.CertificationStatus;
import ma.marocsphere.modules.guides.events.GuideListingChanged;
import ma.marocsphere.modules.guides.models.Guide;
import ma.marocsphere.modules.guides.models.PrivateTour;
import ma.marocsphere.modules.guides.repositories.GuideRepository;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.models.UserStatus;
import ma.marocsphere.modules.users.services.AccountProfile;
import ma.marocsphere.modules.users.services.UserService;
import org.bson.types.ObjectId;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

/**
 * Guide profiles: the guide's own and their private tour (inventory #76, #81), the marketplace
 * (#74, #77) and the admin list, create, edit with certification, suspend and close (#74, #75,
 * #80, #81).
 */
@Service
public class GuideService implements AccountProfile {

	private final GuideRepository guides;
	private final UserService users;
	private final DmcService dmcs;
	private final MongoTemplate mongo;
	private final ApplicationEventPublisher events;

	public GuideService(GuideRepository guides, UserService users, DmcService dmcs, MongoTemplate mongo,
			ApplicationEventPublisher events) {
		this.events = events;
		this.guides = guides;
		this.users = users;
		this.dmcs = dmcs;
		this.mongo = mongo;
	}

	// ── AccountProfile ───────────────────────────────────────────────────────

	public Guide createFor(String userId, String city, List<String> languages) {
		return save(new Guide(userId, city, languages));
	}

	@Override
	public Role role() {
		return Role.GUIDE;
	}

	@Override
	public Optional<String> profileId(String userId) {
		return guides.findByUserId(userId).map(Guide::getId);
	}

	@Override
	public void onAccountEnabledChanged(String userId, boolean enabled) {
		mongo.updateFirst(Query.query(Criteria.where("userId").is(userId)),
				new Update().set("accountEnabled", enabled).inc("version", 1), Guide.class);
		guides.findByUserId(userId).ifPresent(this::announce);
	}

	/** Bio and licence number identify the person; the guide is no longer listed or bookable. */
	@Override
	public void anonymise(String userId) {
		guides.findByUserId(userId).ifPresent(guide -> {
			guide.setBio(null);
			guide.setLicenseNumber(null);
			guide.setVisitPoint(null);
			guide.setAvailable(false);
			guide.setAccountEnabled(false);
			guide.setPrivateTour(withEnabled(guide.getPrivateTour(), false));
			announce(save(guide));
		});
	}

	// ── The guide's own ──────────────────────────────────────────────────────

	public Guide requireOwn(String userId) {
		return guides.findByUserId(userId)
			.orElseThrow(() -> new AppException(ErrorCode.NOT_FOUND, "Guide profile not found"));
	}

	public GuideResponse view(Guide g) {
		return GuideResponse.of(g, users.requireAccountOf(g.getUserId()));
	}

	public GuideResponse updateOwn(String userId, GuideDtos.Profile req) {
		Guide guide = requireOwn(userId);
		applyProfile(guide, req, false);
		return view(announce(save(guide)));
	}

	/**
	 * Saves where travellers may come, or null to remove it. Apart from the profile, whose form replaces every field:
	 * a form that does not know the point must not erase it.
	 */
	public VisitPoint updateVisitPoint(String userId, VisitPointRequest req) {
		Guide guide = requireOwn(userId);
		guide.setVisitPoint(req == null ? null : req.toPoint(guide.getVisitPoint(), Instant.now()));
		return save(guide).getVisitPoint();
	}

	/** ADR-002 D-1. Turning it on needs a price and a confirmed address (D-84). Currency: MAD (D-39). */
	public PrivateTour updatePrivateTour(String userId, GuideDtos.PrivateTourRequest req) {
		Guide guide = requireOwn(userId);
		if (req.maxHours() < req.minHours()) {
			throw UserService.invalidField("maxHours", "maxHours must be at least minHours");
		}
		if (req.enabled() && req.pricePerHour() == null) {
			throw UserService.invalidField("pricePerHour", "A price is required to offer private tours");
		}
		boolean switchedOn = req.enabled() && (guide.getPrivateTour() == null || !guide.getPrivateTour().enabled());
		if (switchedOn) {
			users.requireConfirmedEmail(userId);
		}
		PrivateTour tour = new PrivateTour(req.enabled(), req.pricePerHour(), "MAD", req.minHours(), req.maxHours(),
				req.minNoticeHours());
		guide.setPrivateTour(tour);
		save(guide);
		return tour;
	}

	// ── Marketplace ──────────────────────────────────────────────────────────

	/**
	 * Listed guides only (certified, available, account enabled), best rated first. {@code city}
	 * matches the whole value ignoring case and accents; {@code language} is a tag the guide speaks.
	 */
	public Page<PublicGuideResponse> publicPage(String city, String language, Pageable pageable) {
		Criteria criteria = listedCriteria();
		if (city != null && !city.isBlank()) {
			criteria = criteria.and("cityKey").is(NameKey.of(city));
		}
		if (language != null && !language.isBlank()) {
			criteria = criteria.and("languages").is(language.trim());
		}
		Query countQuery = Query.query(criteria);
		List<Guide> content = mongo.find(Query.query(criteria).with(pageable), Guide.class);
		return PageableExecutionUtils.getPage(toPublic(content), pageable, () -> mongo.count(countQuery, Guide.class));
	}

	/** What {@link #publicPage} can be filtered by: only values that give a result. */
	public GuideDtos.Filters publicFilters() {
		return new GuideDtos.Filters(FilterChoices.typed(mongo, Guide.class, listedCriteria(), "city", "cityKey"),
				FilterChoices.of(mongo, Guide.class, listedCriteria(), "languages"));
	}

	public PublicGuideResponse publicProfile(String id) {
		return toPublic(List.of(requireListed(id))).getFirst();
	}

	/** A listed guide, or 404: their public page and their experiences. */
	public Guide requireListed(String id) {
		return findById(id).filter(Guide::isListed)
			.orElseThrow(() -> new AppException(ErrorCode.NOT_FOUND, "Guide not found"));
	}

	/** The guides with these ids (unknown or malformed ids are left out), by id. */
	public Map<String, Guide> findByIds(Collection<String> ids) {
		List<String> valid = ids.stream().filter(id -> id != null && ObjectId.isValid(id)).distinct().toList();
		return guides.findAllById(valid).stream().collect(Collectors.toMap(Guide::getId, Function.identity()));
	}

	/** The public profiles of these guides, by id: unknown or unlisted ones are left out (favorites, 3.6). */
	public Map<String, PublicGuideResponse> publicProfiles(Collection<String> ids) {
		List<Guide> listed = findByIds(ids).values().stream().filter(Guide::isListed).toList();
		return toPublic(listed).stream().collect(Collectors.toMap(PublicGuideResponse::id, Function.identity()));
	}

	private List<PublicGuideResponse> toPublic(List<Guide> list) {
		Map<String, User> people = users.findByIds(list.stream().map(Guide::getUserId).toList());
		return list.stream().map(g -> PublicGuideResponse.of(g, people.get(g.getUserId()))).toList();
	}

	/** Shown to visitors: {@link Guide#isListed()}, for a query (lists, sitemap). */
	public static Criteria listedCriteria() {
		return Criteria.where("accountEnabled").is(true)
			.and("available").is(true)
			.and("certificationStatus").is(CertificationStatus.CERTIFIED);
	}

	// ── Admin ────────────────────────────────────────────────────────────────

	public Guide require(String id) {
		return findById(id).orElseThrow(() -> new AppException(ErrorCode.NOT_FOUND, "Guide not found"));
	}

	public Page<GuideResponse> adminPage(UserStatus status, String q, Pageable pageable) {
		Page<User> accounts = users.page(Role.GUIDE, status, q, pageable);
		Map<String, Guide> byUser = guides.findByUserIdIn(accounts.map(User::getId).getContent())
			.stream()
			.collect(Collectors.toMap(Guide::getUserId, Function.identity()));
		return accounts.map(u -> byUser.containsKey(u.getId()) ? GuideResponse.of(byUser.get(u.getId()), u) : null);
	}

	public GuideResponse adminCreate(GuideDtos.Create req) {
		User user = users.newUserByAdmin(req.account(), Role.GUIDE);
		Guide guide = new Guide(user.getId(), null, null);
		guide.setDmcId(dmcs.resolve(req.dmcId()));
		guide.setCertificationStatus(req.certificationStatus() == null ? CertificationStatus.PENDING : req.certificationStatus());
		guide.setCertificationScore(req.certificationScore());
		applyProfile(guide, req.profile(), true);
		users.insertWithProfile(user, () -> save(guide));
		return GuideResponse.of(guide, user);
	}

	/** Certification is set here (inventory #81): only an admin certifies, rejects or re-opens. */
	public GuideResponse adminUpdate(String id, GuideDtos.Update req) {
		Guide guide = require(id);
		guide.setDmcId(dmcs.resolve(req.dmcId()));
		guide.setCertificationStatus(req.certificationStatus());
		guide.setCertificationScore(req.certificationScore());
		applyProfile(guide, req.profile(), true);
		User user = users.updateIdentity(guide.getUserId(), req.account());
		return GuideResponse.of(announce(save(guide)), user);
	}

	// ── Helpers ──────────────────────────────────────────────────────────────

	/** Tells the modules that copy "is this guide listed" (experiences) what it is now. */
	private Guide announce(Guide guide) {
		events.publishEvent(new GuideListingChanged(guide.getId(), guide.isListed()));
		return guide;
	}

	private Optional<Guide> findById(String id) {
		return id == null || !ObjectId.isValid(id) ? Optional.empty() : guides.findById(id);
	}

	/**
	 * A new licence number typed by a certified guide sends them back to PENDING and switches
	 * {@code available} off (an admin sets both at once without that). A guide who is not
	 * certified cannot ask to be {@code available}: that is refused.
	 */
	private static void applyProfile(Guide guide, GuideDtos.Profile req, boolean byAdmin) {
		String license = blankToNull(req.licenseNumber());
		boolean wasCertified = guide.getCertificationStatus() == CertificationStatus.CERTIFIED;
		if (!byAdmin && wasCertified && guide.getLicenseNumber() != null
				&& !Objects.equals(guide.getLicenseNumber(), license)) {
			guide.setCertificationStatus(CertificationStatus.PENDING);
		}
		boolean certified = guide.getCertificationStatus() == CertificationStatus.CERTIFIED;
		boolean wantsAvailable = Boolean.TRUE.equals(req.available());
		if (wantsAvailable && !wasCertified) {
			throw new AppException(ErrorCode.GUIDE_NOT_CERTIFIED,
					"The guide must be certified by an admin before being available");
		}
		guide.setBio(blankToNull(req.bio()));
		guide.setCity(blankToNull(req.city()));
		guide.setLanguages(req.languages());
		guide.setSpecialties(req.specialties() == null ? null : req.specialties().stream().map(String::trim).toList());
		guide.setYearsOfExperience(req.yearsOfExperience());
		guide.setLicenseNumber(license);
		guide.setAvailable(wantsAvailable && certified);
	}

	private static PrivateTour withEnabled(PrivateTour t, boolean enabled) {
		return t == null ? PrivateTour.disabled()
				: new PrivateTour(enabled, t.pricePerHour(), t.currency(), t.minHours(), t.maxHours(), t.minNoticeHours());
	}

	private static String blankToNull(String s) {
		return s == null || s.isBlank() ? null : s.trim();
	}

	// ── Kept by reviews (3.6) ─────────────────────────────────────────────────

	/**
	 * The guide's rating, recomputed from the visible reviews. {@code version} moves, so a profile
	 * edit loaded before cannot write the old rating back.
	 */
	public void setRating(String id, double average, int count) {
		mongo.updateFirst(Query.query(Criteria.where("_id").is(id)),
				new Update().set("ratingAverage", average).set("ratingCount", count).inc("version", 1), Guide.class);
	}

	private Guide save(Guide guide) {
		try {
			return guides.save(guide);
		}
		catch (OptimisticLockingFailureException ex) {
			throw new AppException(ErrorCode.CONFLICT, "The profile changed meanwhile: reload it and try again");
		}
	}
}
