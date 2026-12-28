package ma.marocsphere.modules.artisans.services;

import java.time.Instant;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.common.FilterChoice;
import ma.marocsphere.core.common.VisitPoint;
import ma.marocsphere.core.common.VisitPointRequest;
import ma.marocsphere.core.database.FilterChoices;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.core.text.NameKey;
import ma.marocsphere.modules.artisans.dto.ArtisanFilters;
import ma.marocsphere.modules.artisans.dto.ArtisanProfileRequest;
import ma.marocsphere.modules.artisans.dto.ArtisanResponse;
import ma.marocsphere.modules.artisans.dto.PublicArtisanResponse;
import ma.marocsphere.modules.artisans.models.Artisan;
import ma.marocsphere.modules.artisans.repositories.ArtisanRepository;
import ma.marocsphere.modules.cooperatives.dto.CooperativeSummary;
import ma.marocsphere.modules.cooperatives.models.Cooperative;
import ma.marocsphere.modules.cooperatives.services.CooperativeService;
import ma.marocsphere.modules.dmcs.services.DmcService;
import ma.marocsphere.modules.users.dto.AccountFields;
import ma.marocsphere.modules.users.dto.AccountSummary;
import ma.marocsphere.modules.users.dto.NewAccountFields;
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
import org.springframework.stereotype.Service;

/**
 * Artisan profiles: the artisan's own (inventory #18, #21), the marketplace (#19, #20) and the
 * admin list, create, edit, suspend and close (#17, #19, #21, #22).
 */
@Service
public class ArtisanService implements AccountProfile {

	private final ArtisanRepository artisans;
	private final UserService users;
	private final CooperativeService cooperatives;
	private final DmcService dmcs;
	private final MongoTemplate mongo;

	public ArtisanService(ArtisanRepository artisans, UserService users, CooperativeService cooperatives, DmcService dmcs,
			MongoTemplate mongo) {
		this.artisans = artisans;
		this.users = users;
		this.cooperatives = cooperatives;
		this.dmcs = dmcs;
		this.mongo = mongo;
	}

	// ── AccountProfile ───────────────────────────────────────────────────────

	/** {@code cooperativeId} null = independent. */
	public Artisan createFor(String userId, String craftCategory, String city, String cooperativeId,
			boolean exportEligible) {
		return save(new Artisan(userId, craftCategory, city, cooperativeId, exportEligible));
	}

	@Override
	public Role role() {
		return Role.ARTISAN;
	}

	@Override
	public Optional<String> profileId(String userId) {
		return artisans.findByUserId(userId).map(Artisan::getId);
	}

	@Override
	public void onAccountEnabledChanged(String userId, boolean enabled) {
		mongo.updateFirst(Query.query(Criteria.where("userId").is(userId)),
				new Update().set("accountEnabled", enabled).inc("version", 1), Artisan.class);
	}

	/**
	 * The pick-up address is a home; the bio may name the person. Craft and city stay: they say
	 * nothing about who it was, and past orders show them. No longer shown in the marketplace.
	 */
	@Override
	public void anonymise(String userId) {
		artisans.findByUserId(userId).ifPresent(artisan -> {
			artisan.setBio(null);
			artisan.setPickupAddress(null);
			artisan.setVisitPoint(null);
			artisan.setAccountEnabled(false);
			save(artisan);
		});
	}

	// ── The artisan's own ────────────────────────────────────────────────────

	public Artisan requireOwn(String userId) {
		return artisans.findByUserId(userId)
			.orElseThrow(() -> new AppException(ErrorCode.NOT_FOUND, "Artisan profile not found"));
	}

	public ArtisanResponse updateOwn(String userId, ArtisanProfileRequest req) {
		Artisan artisan = requireOwn(userId);
		applyProfile(artisan, req, userId, "");
		return view(save(artisan));
	}

	/**
	 * Saves where travellers may come, or null to remove it. Apart from the profile, whose form replaces every field:
	 * a form that does not know the point must not erase it.
	 */
	public VisitPoint updateVisitPoint(String userId, VisitPointRequest req) {
		Artisan artisan = requireOwn(userId);
		artisan.setVisitPoint(req == null ? null : req.toPoint(artisan.getVisitPoint(), Instant.now()));
		return save(artisan).getVisitPoint();
	}

	public ArtisanResponse view(Artisan a) {
		Cooperative coop = a.getCooperativeId() == null ? null : cooperatives.findById(a.getCooperativeId()).orElse(null);
		return ArtisanResponse.of(a, AccountSummary.of(users.requireAccountOf(a.getUserId())), CooperativeSummary.of(coop));
	}

	// ── Marketplace ──────────────────────────────────────────────────────────

	/**
	 * The public list: artisans whose account is enabled, best rated first. Filters match whole
	 * values, ignoring case and accents ({@code city=fes} finds "Fès").
	 */
	public Page<PublicArtisanResponse> publicPage(String city, String craftCategory, String cooperativeId,
			Pageable pageable) {
		Criteria criteria = publicCriteria();
		if (city != null && !city.isBlank()) {
			criteria = criteria.and("cityKey").is(NameKey.of(city));
		}
		if (craftCategory != null && !craftCategory.isBlank()) {
			criteria = criteria.and("craftKey").is(NameKey.of(craftCategory));
		}
		if (cooperativeId != null && !cooperativeId.isBlank()) {
			if (!ObjectId.isValid(cooperativeId)) {
				return Page.empty(pageable);
			}
			criteria = criteria.and("cooperativeId").is(cooperativeId);
		}
		Query countQuery = Query.query(criteria);
		List<Artisan> content = mongo.find(Query.query(criteria).with(pageable), Artisan.class);
		List<PublicArtisanResponse> views = toPublic(content);
		return PageableExecutionUtils.getPage(views, pageable, () -> mongo.count(countQuery, Artisan.class));
	}

	private static Criteria publicCriteria() {
		return Criteria.where("accountEnabled").is(true);
	}

	/** What {@link #publicPage} can be filtered by: only values that give a result. */
	public ArtisanFilters publicFilters() {
		List<FilterChoice> byCooperative = FilterChoices.of(mongo, Artisan.class, publicCriteria(), "cooperativeId");
		Map<String, Cooperative> coops = cooperatives.findByIds(byCooperative.stream().map(FilterChoice::value).toList());
		List<ArtisanFilters.CooperativeChoice> named = byCooperative.stream()
			.filter(c -> coops.containsKey(c.value()))
			.map(c -> new ArtisanFilters.CooperativeChoice(c.value(), coops.get(c.value()).getName(), c.count()))
			.sorted(Comparator.comparing(c -> NameKey.of(c.name())))
			.toList();
		return new ArtisanFilters(FilterChoices.typed(mongo, Artisan.class, publicCriteria(), "city", "cityKey"),
				FilterChoices.typed(mongo, Artisan.class, publicCriteria(), "craftCategory", "craftKey"), named);
	}

	public PublicArtisanResponse publicProfile(String id) {
		Artisan a = findById(id).filter(Artisan::isAccountEnabled)
			.orElseThrow(() -> new AppException(ErrorCode.NOT_FOUND, "Artisan not found"));
		return toPublic(List.of(a)).getFirst();
	}

	/** The public profiles of these artisans, by id: unknown or disabled ones are left out (favorites, 3.6). */
	public Map<String, PublicArtisanResponse> publicProfiles(Collection<String> ids) {
		List<Artisan> enabled = findByIds(ids).values().stream().filter(Artisan::isAccountEnabled).toList();
		return toPublic(enabled).stream().collect(Collectors.toMap(PublicArtisanResponse::id, Function.identity()));
	}

	/** One read of `users` and one of `cooperatives` for the whole list. */
	private List<PublicArtisanResponse> toPublic(List<Artisan> list) {
		Map<String, User> people = users.findByIds(list.stream().map(Artisan::getUserId).toList());
		Map<String, Cooperative> coops = cooperatives
			.findByIds(list.stream().map(Artisan::getCooperativeId).filter(Objects::nonNull).toList());
		return list.stream()
			.map(a -> PublicArtisanResponse.of(a, people.get(a.getUserId()),
					CooperativeSummary.of(a.getCooperativeId() == null ? null : coops.get(a.getCooperativeId()))))
			.toList();
	}

	// ── Admin ────────────────────────────────────────────────────────────────

	public Optional<Artisan> findByUserId(String userId) {
		return artisans.findByUserId(userId);
	}

	/** The artisans with these profile ids, by id (unknown ids are left out). */
	public Map<String, Artisan> findByIds(Collection<String> ids) {
		List<String> valid = ids.stream().filter(ObjectId::isValid).distinct().toList();
		return artisans.findAllById(valid).stream().collect(Collectors.toMap(Artisan::getId, Function.identity()));
	}

	public Artisan require(String id) {
		return findById(id).orElseThrow(() -> new AppException(ErrorCode.NOT_FOUND, "Artisan not found"));
	}

	public Page<ArtisanResponse> adminPage(UserStatus status, String q, Pageable pageable) {
		Page<User> accounts = users.page(Role.ARTISAN, status, q, pageable);
		Map<String, Artisan> byUser = artisans.findByUserIdIn(accounts.map(User::getId).getContent())
			.stream()
			.collect(Collectors.toMap(Artisan::getUserId, Function.identity()));
		Map<String, Cooperative> coops = cooperatives.findByIds(
				byUser.values().stream().map(Artisan::getCooperativeId).filter(Objects::nonNull).toList());
		return accounts.map(u -> {
			Artisan a = byUser.get(u.getId());
			return a == null ? null
					: ArtisanResponse.of(a, AccountSummary.of(u),
							CooperativeSummary.of(a.getCooperativeId() == null ? null : coops.get(a.getCooperativeId())));
		});
	}

	public ArtisanResponse adminCreate(NewAccountFields account, ArtisanProfileRequest profile, String dmcId) {
		User user = users.newUserByAdmin(account, Role.ARTISAN);
		String dmc = dmcs.resolve(dmcId);
		Artisan artisan = new Artisan(user.getId(), null, null, null, false);
		// Resolved before the transaction: it may create a cooperative (see CooperativeService).
		applyProfile(artisan, profile, null, "profile.");
		artisan.setDmcId(dmc);
		users.insertWithProfile(user, () -> save(artisan));
		return view(artisan);
	}

	public ArtisanResponse adminUpdate(String id, AccountFields account, ArtisanProfileRequest profile, String dmcId) {
		Artisan artisan = require(id);
		String dmc = dmcs.resolve(dmcId);
		applyProfile(artisan, profile, null, "profile.");
		artisan.setDmcId(dmc);
		users.updateIdentity(artisan.getUserId(), account);
		return view(save(artisan));
	}

	// ── Helpers ──────────────────────────────────────────────────────────────

	private Optional<Artisan> findById(String id) {
		return id == null || !ObjectId.isValid(id) ? Optional.empty() : artisans.findById(id);
	}

	/**
	 * @param creatorUserId recorded on a cooperative created from a typed name; null when an
	 *                      admin typed it
	 */
	private void applyProfile(Artisan artisan, ArtisanProfileRequest req, String creatorUserId, String fieldPrefix) {
		if (req.pickupAddress() != null && !"MA".equals(req.pickupAddress().countryCode())) {
			throw UserService.invalidField(fieldPrefix + "pickupAddress.countryCode",
					"The pick-up address must be in Morocco (MA)");
		}
		artisan.setCooperativeId(cooperatives.resolveForArtisan(req.cooperativeId(), req.cooperativeName(), req.city(),
				creatorUserId, fieldPrefix));
		artisan.setCraftCategory(req.craftCategory().trim());
		artisan.setBio(blankToNull(req.bio()));
		artisan.setCity(blankToNull(req.city()));
		artisan.setExportEligible(Boolean.TRUE.equals(req.exportEligible()));
		artisan.setPickupAddress(req.pickupAddress() == null ? null : req.pickupAddress().toAddress(null, null));
	}

	private static String blankToNull(String s) {
		return s == null || s.isBlank() ? null : s.trim();
	}

	// ── Kept by reviews (3.6) ─────────────────────────────────────────────────

	/**
	 * The artisan's rating, recomputed from the visible reviews. {@code version} moves, so a profile
	 * edit loaded before cannot write the old rating back.
	 */
	public void setRating(String id, double average, int count) {
		mongo.updateFirst(Query.query(Criteria.where("_id").is(id)),
				new Update().set("ratingAverage", average).set("ratingCount", count).inc("version", 1), Artisan.class);
	}

	private Artisan save(Artisan artisan) {
		try {
			return artisans.save(artisan);
		}
		catch (OptimisticLockingFailureException ex) {
			throw new AppException(ErrorCode.CONFLICT, "The profile changed meanwhile: reload it and try again");
		}
	}
}
