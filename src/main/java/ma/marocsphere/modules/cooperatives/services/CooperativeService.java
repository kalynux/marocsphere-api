package ma.marocsphere.modules.cooperatives.services;

import java.time.Clock;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.core.images.Photos;
import ma.marocsphere.core.text.NameKey;
import ma.marocsphere.modules.artisans.models.Artisan;
import ma.marocsphere.modules.artisans.repositories.ArtisanRepository;
import ma.marocsphere.modules.cooperatives.dto.CooperativeRequest;
import ma.marocsphere.modules.cooperatives.models.Cooperative;
import ma.marocsphere.modules.cooperatives.repositories.CooperativeRepository;
import ma.marocsphere.modules.users.services.UserService;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Cooperatives (D-37): the public search sign-up uses, the find-or-create when an artisan types
 * a new name, and the admin list, create, edit, delete and merge.
 */
@Service
public class CooperativeService {

	/** The search returns at most this many, best first: it feeds an autocomplete. */
	static final int SEARCH_LIMIT = 20;

	private final CooperativeRepository cooperatives;
	private final ArtisanRepository artisans;
	private final MongoTemplate mongo;
	private final Photos photos;
	private final Clock clock;
	private final TransactionTemplate tx;

	public CooperativeService(CooperativeRepository cooperatives, ArtisanRepository artisans, MongoTemplate mongo,
			Photos photos, Clock clock, PlatformTransactionManager transactionManager) {
		this.cooperatives = cooperatives;
		this.artisans = artisans;
		this.mongo = mongo;
		this.photos = photos;
		this.clock = clock;
		this.tx = new TransactionTemplate(transactionManager);
	}

	// ── Read ─────────────────────────────────────────────────────────────────

	public Optional<Cooperative> findById(String id) {
		if (id == null || !ObjectId.isValid(id)) {
			return Optional.empty();
		}
		return cooperatives.findById(id);
	}

	public Cooperative require(String id) {
		return findById(id).orElseThrow(() -> new AppException(ErrorCode.NOT_FOUND, "Cooperative not found"));
	}

	public Map<String, Cooperative> findByIds(Collection<String> ids) {
		return cooperatives.findAllById(ids.stream().filter(id -> id != null && ObjectId.isValid(id)).distinct().toList())
			.stream()
			.collect(Collectors.toMap(Cooperative::getId, Function.identity()));
	}

	/**
	 * Sign-up's autocomplete (inventory #49): cooperatives whose name contains what was typed,
	 * ignoring case, accents, spaces and punctuation. Names starting with it come first.
	 *
	 * @throws AppException VALIDATION_ERROR when {@code q} has fewer than 2 letters or digits
	 */
	public List<Cooperative> search(String q) {
		String key = NameKey.of(q);
		if (key.length() < 2) {
			throw UserService.invalidField("q", "Type at least 2 letters");
		}
		// NameKey keeps only letters and digits: nothing to escape in the pattern.
		List<Cooperative> found = mongo.find(Query.query(Criteria.where("nameKey").regex(key))
			.with(Sort.by("nameKey"))
			.limit(200), Cooperative.class);
		return found.stream()
			.sorted((a, b) -> Boolean.compare(!a.getNameKey().startsWith(key), !b.getNameKey().startsWith(key)))
			.limit(SEARCH_LIMIT)
			.toList();
	}

	/** The admin list, by name; {@code q} as in {@link #search}. */
	public Page<Cooperative> page(String q, Pageable pageable) {
		Query query = new Query();
		String key = NameKey.of(q);
		if (!key.isEmpty()) {
			query.addCriteria(Criteria.where("nameKey").regex(key));
		}
		Query countQuery = Query.of(query);
		List<Cooperative> content = mongo.find(query.with(pageable), Cooperative.class);
		return PageableExecutionUtils.getPage(content, pageable, () -> mongo.count(countQuery, Cooperative.class));
	}

	/** How many artisans belong to each of these cooperatives (absent = none). */
	public Map<String, Long> artisanCounts(Collection<String> cooperativeIds) {
		List<ObjectId> ids = cooperativeIds.stream().filter(ObjectId::isValid).map(ObjectId::new).toList();
		Map<String, Long> counts = new HashMap<>();
		if (ids.isEmpty()) {
			return counts;
		}
		mongo.getCollection(Collections.ARTISANS)
			.aggregate(List.of(new Document("$match", new Document("cooperativeId", new Document("$in", ids))),
					new Document("$group", new Document("_id", "$cooperativeId").append("n", new Document("$sum", 1)))))
			.forEach(d -> counts.put(d.getObjectId("_id").toHexString(), ((Number) d.get("n")).longValue()));
		return counts;
	}

	// ── Sign-up (D-37) ───────────────────────────────────────────────────────

	/**
	 * Which cooperative an artisan's form names: an id picked from the search, a typed name
	 * (found or created), or neither (independent: null). Used by sign-up, the artisan's own
	 * profile and the admin forms; {@code fieldPrefix} names the fields in validation errors.
	 */
	public String resolveForArtisan(String cooperativeId, String cooperativeName, String city, String createdByUserId,
			String fieldPrefix) {
		boolean byId = cooperativeId != null && !cooperativeId.isBlank();
		boolean byName = cooperativeName != null && !cooperativeName.isBlank();
		if (byId && byName) {
			throw UserService.invalidField(fieldPrefix + "cooperativeName",
					"Give the cooperative found by search, or its name, not both");
		}
		if (byId) {
			return findById(cooperativeId.trim()).map(Cooperative::getId)
				.orElseThrow(() -> UserService.invalidField(fieldPrefix + "cooperativeId", "No cooperative with this id"));
		}
		if (byName) {
			return findOrCreate(cooperativeName, city, createdByUserId).map(Cooperative::getId)
				.orElseThrow(() -> UserService.invalidField(fieldPrefix + "cooperativeName",
						"Cooperative name must contain letters"));
		}
		return null;
	}

	/**
	 * The cooperative with this name, ignoring case, accents, spaces and punctuation; created
	 * if there is none. Two sign-ups typing the same new name at once get the same cooperative:
	 * the unique index on {@code nameKey} (M0002) rejects the second insert, which then reads the
	 * first one's.
	 *
	 * <p>Runs outside any transaction on purpose: a duplicate-key error would abort it. A
	 * cooperative left behind by a sign-up that then fails is harmless (admins merge or delete).
	 *
	 * @return empty when the name has no letters or digits at all
	 */
	public Optional<Cooperative> findOrCreate(String name, String city, String createdByUserId) {
		String key = NameKey.of(name);
		if (key.isEmpty()) {
			return Optional.empty();
		}
		Optional<Cooperative> existing = cooperatives.findByNameKey(key);
		if (existing.isPresent()) {
			return existing;
		}
		try {
			return Optional.of(cooperatives.insert(new Cooperative(displayName(name), key, blankToNull(city), createdByUserId)));
		}
		catch (DuplicateKeyException raced) {
			return cooperatives.findByNameKey(key);
		}
	}

	// ── Admin ────────────────────────────────────────────────────────────────

	public Cooperative create(CooperativeRequest req) {
		String key = requireKey(req.name());
		if (cooperatives.findByNameKey(key).isPresent()) {
			throw new AppException(ErrorCode.COOPERATIVE_NAME_TAKEN);
		}
		try {
			return cooperatives.insert(new Cooperative(displayName(req.name()), key, blankToNull(req.city()), null));
		}
		catch (DuplicateKeyException raced) {
			throw new AppException(ErrorCode.COOPERATIVE_NAME_TAKEN);
		}
	}

	public Cooperative update(String id, CooperativeRequest req) {
		Cooperative coop = require(id);
		String key = requireKey(req.name());
		cooperatives.findByNameKey(key).filter(other -> !other.getId().equals(id)).ifPresent(other -> {
			throw new AppException(ErrorCode.COOPERATIVE_NAME_TAKEN, ErrorCode.COOPERATIVE_NAME_TAKEN.defaultMessage(),
					Map.of("existingId", other.getId()));
		});
		String city = blankToNull(req.city());
		if (coop.isPublished()) {
			CooperativePageService.requireComplete(city, coop.getPage());
		}
		// These fields only: its page may be changed at the same time.
		Update names = new Update().set("name", displayName(req.name())).set("nameKey", key).set("updatedAt", clock.instant());
		try {
			mongo.updateFirst(Query.query(Criteria.where("_id").is(coop.getId())),
					city == null ? names.unset("city") : names.set("city", city), Cooperative.class);
			return require(id);
		}
		catch (DuplicateKeyException raced) {
			throw new AppException(ErrorCode.COOPERATIVE_NAME_TAKEN);
		}
	}

	/** Only an empty cooperative can be deleted; otherwise merge it into another one. */
	public void delete(String id) {
		Cooperative coop = require(id);
		long members = artisans.countByCooperativeId(coop.getId());
		if (members > 0) {
			throw new AppException(ErrorCode.COOPERATIVE_IN_USE,
					"Artisans belong to this cooperative: merge it into another one instead",
					Map.of("artisanCount", members));
		}
		long departures = mongo.count(Query.query(ofCooperative(coop).and("status").ne("CANCELLED")
			.and("startDate").gt(clock.instant())), Collections.DEPARTURES);
		if (departures > 0) {
			throw new AppException(ErrorCode.COOPERATIVE_IN_USE, "Travellers can still join its departures: cancel them first",
					Map.of("departureCount", departures));
		}
		cooperatives.delete(coop);
		deleteCover(coop);
	}

	/**
	 * A duplicate ({@code id}) is folded into the cooperative that stays ({@code intoId}): its
	 * artisans and its departures move over, then it is deleted, with its page and its licences. One transaction.
	 */
	public Cooperative merge(String id, String intoId) {
		if (id.equals(intoId)) {
			throw UserService.invalidField("intoId", "A cooperative cannot be merged into itself");
		}
		Cooperative from = require(id);
		Cooperative into = findById(intoId)
			.orElseThrow(() -> UserService.invalidField("intoId", "No cooperative with this id"));
		tx.executeWithoutResult(status -> {
			mongo.updateMulti(Query.query(Criteria.where("cooperativeId").is(from.getId())),
					new Update().set("cooperativeId", into.getId()).set("independent", false), Artisan.class);
			mongo.updateMulti(Query.query(ofCooperative(from)), new Update().set("cooperativeId", new ObjectId(into.getId())),
					Collections.DEPARTURES);
			mongo.updateMulti(Query.query(Criteria.where("cooperativeId").is(new ObjectId(from.getId()))),
					new Update().set("cooperativeId", new ObjectId(into.getId())), Collections.NETWORK_PARTNERS);
			cooperatives.delete(from);
		});
		deleteCover(from);
		return into;
	}

	/** Its departures (D-213), by the name of their collection: that module knows this one. */
	private static Criteria ofCooperative(Cooperative c) {
		return Criteria.where("cooperativeId").is(new ObjectId(c.getId()));
	}

	private void deleteCover(Cooperative gone) {
		if (gone.getCover() != null) {
			photos.deleteQuietly(gone.getCover());
		}
	}

	private static String requireKey(String name) {
		String key = NameKey.of(name);
		if (key.isEmpty()) {
			throw UserService.invalidField("name", "Name must contain letters");
		}
		return key;
	}

	/** As typed, with runs of spaces made one. */
	private static String displayName(String name) {
		return name.trim().replaceAll("\\s+", " ");
	}

	private static String blankToNull(String s) {
		return s == null || s.isBlank() ? null : s.trim();
	}
}
