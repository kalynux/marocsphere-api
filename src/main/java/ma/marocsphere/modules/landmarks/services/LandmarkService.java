package ma.marocsphere.modules.landmarks.services;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.core.storage.ImageFile;
import ma.marocsphere.core.text.NameKey;
import ma.marocsphere.modules.landmarks.dto.LandmarkDtos;
import ma.marocsphere.modules.landmarks.models.Landmark;
import ma.marocsphere.modules.landmarks.models.LandmarkCategory;
import ma.marocsphere.modules.landmarks.repositories.LandmarkRepository;
import ma.marocsphere.modules.users.services.UserService;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.geo.Circle;
import org.springframework.data.geo.Point;
import org.springframework.data.mongodb.MongoTransactionManager;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.TextCriteria;
import org.springframework.data.mongodb.core.query.TextQuery;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

/**
 * Landmarks (3.8, ADR-001 § 12): public to everyone (D-25), kept by admins, by hand or by CSV
 * import (D-60). Unique by name and zone, ignoring case and accents.
 */
@Service
public class LandmarkService {

	/** The most markers one map answer holds. */
	public static final int MAX_PINS = 2000;

	/** The most rows one CSV import takes. */
	public static final int MAX_IMPORT_ROWS = 5000;

	/** The most line errors an import answer lists. */
	static final int MAX_REPORTED_ERRORS = 100;

	private static final double EARTH_RADIUS_KM = 6378.1;

	private final LandmarkRepository landmarks;
	private final MongoTemplate mongo;
	private final Validator validator;
	private final TransactionTemplate tx;

	public LandmarkService(LandmarkRepository landmarks, MongoTemplate mongo, Validator validator,
			MongoTransactionManager transactionManager) {
		this.landmarks = landmarks;
		this.mongo = mongo;
		this.validator = validator;
		this.tx = new TransactionTemplate(transactionManager);
	}

	/**
	 * What a list or the map narrows to. {@code near} (latitude, longitude) with {@code radiusKm}
	 * keeps the landmarks within that distance.
	 */
	public record Filter(String q, LandmarkCategory category, String zone, Boolean unesco, double[] near,
			double radiusKm) {

		public static final double DEFAULT_RADIUS_KM = 10;

		public static final double MAX_RADIUS_KM = 500;
	}

	// ── Reading ──────────────────────────────────────────────────────────────

	/** By name; with {@code q} and {@code byRelevance}, the best matches first. */
	public Page<Landmark> page(Filter f, Pageable pageable, boolean byRelevance) {
		Query query = query(f, byRelevance);
		Query count = Query.of(query).limit(0).skip(0);
		List<Landmark> content = mongo.find(query.with(pageable), Landmark.class);
		return PageableExecutionUtils.getPage(content, pageable, () -> mongo.count(count, Landmark.class));
	}

	/** Every match for the map, by name, at most {@link #MAX_PINS}. */
	public List<Landmark> pins(Filter f) {
		Query query = query(f, false).with(Sort.by("nameKey", "_id")).limit(MAX_PINS);
		query.fields().include("name", "category", "zone", "location", "priceCategory", "unesco");
		return mongo.find(query, Landmark.class);
	}

	/** The zones with landmarks, as first spelled, by name. */
	public List<LandmarkDtos.ZoneCount> zones() {
		List<Document> pipeline = List.of(
				new Document("$sort", new Document("createdAt", 1)),
				new Document("$group", new Document("_id", "$zoneKey").append("zone", new Document("$first", "$zone"))
					.append("count", new Document("$sum", 1))),
				new Document("$sort", new Document("_id", 1)));
		List<LandmarkDtos.ZoneCount> zones = new ArrayList<>();
		mongo.getCollection(mongo.getCollectionName(Landmark.class)).aggregate(pipeline)
			.forEach(d -> zones.add(new LandmarkDtos.ZoneCount(d.getString("zone"), ((Number) d.get("count")).longValue())));
		return zones;
	}

	public Landmark require(String id) {
		return findById(id).orElseThrow(LandmarkService::notFound);
	}

	/** These landmarks, by id: unknown ids are left out (itineraries). */
	public Map<String, Landmark> findByIds(Collection<String> ids) {
		List<String> valid = ids.stream().filter(id -> id != null && ObjectId.isValid(id)).distinct().toList();
		return landmarks.findAllById(valid).stream().collect(Collectors.toMap(Landmark::getId, l -> l));
	}

	// ── Admin ────────────────────────────────────────────────────────────────

	public Landmark create(LandmarkDtos.Request req) {
		Landmark l = new Landmark();
		apply(l, req);
		return save(l);
	}

	public Landmark update(String id, LandmarkDtos.Request req) {
		Landmark l = require(id);
		apply(l, req);
		return save(l);
	}

	/** Itineraries keep the stop, with its title, and show it as unavailable. */
	public void delete(String id) {
		landmarks.delete(require(id));
	}

	/**
	 * Creates the new rows and updates the landmarks already there (same name and zone, D-60), in one
	 * transaction. Any wrong line refuses the whole file: {@code details.lines} lists them.
	 */
	public LandmarkDtos.ImportResult importCsv(MultipartFile file) {
		byte[] bytes = bytesOf(file);
		LandmarkCsv.Sheet sheet;
		try {
			sheet = LandmarkCsv.parse(bytes);
		}
		catch (LandmarkCsv.HeaderError ex) {
			throw importError(Map.of(1, ex.getMessage()), 1);
		}
		List<LandmarkCsv.Row> rows = sheet.rows();
		if (rows.isEmpty()) {
			throw importError(Map.of(1, "The file has a header but no landmark"), 1);
		}
		if (rows.size() > MAX_IMPORT_ROWS) {
			throw importError(Map.of(1, "At most " + MAX_IMPORT_ROWS + " landmarks per file: split it"), 1);
		}
		boolean decimalComma = LandmarkCsv.semicolons(bytes);
		Map<Integer, String> errors = new TreeMap<>();
		Map<String, Integer> seen = new HashMap<>();
		Map<Integer, LandmarkDtos.Request> valid = new LinkedHashMap<>();
		for (LandmarkCsv.Row row : rows) {
			LandmarkDtos.Request req;
			try {
				req = LandmarkCsv.request(row, decimalComma);
			}
			catch (LandmarkCsv.RowError ex) {
				errors.put(row.line(), ex.getMessage());
				continue;
			}
			Set<ConstraintViolation<LandmarkDtos.Request>> violations = validator.validate(req);
			if (!violations.isEmpty()) {
				errors.put(row.line(), violations.stream().map(ConstraintViolation::getMessage).sorted()
					.collect(Collectors.joining("; ")));
				continue;
			}
			Integer first = seen.putIfAbsent(key(req.name(), req.zone()), row.line());
			if (first != null) {
				errors.put(row.line(), "Same name and zone as line " + first);
				continue;
			}
			valid.put(row.line(), req);
		}
		if (!errors.isEmpty()) {
			throw importError(errors, errors.size());
		}
		return tx.execute(status -> write(valid.values(), sheet.columns()));
	}

	private LandmarkDtos.ImportResult write(Collection<LandmarkDtos.Request> requests, Set<String> columns) {
		Map<String, Landmark> existing = landmarks
			.findByNameKeyIn(requests.stream().map(r -> NameKey.of(r.name())).distinct().toList())
			.stream()
			.collect(Collectors.toMap(l -> l.getNameKey() + "|" + l.getZoneKey(), l -> l, (a, b) -> a));
		int created = 0;
		int updated = 0;
		int unchanged = 0;
		List<Landmark> toSave = new ArrayList<>();
		for (LandmarkDtos.Request row : requests) {
			Landmark l = existing.get(key(row.name(), row.zone()));
			LandmarkDtos.Request req = l == null ? row : keepMissing(row, l, columns);
			if (l == null) {
				l = new Landmark();
				created++;
			}
			else if (same(l, req)) {
				unchanged++;
				continue;
			}
			else {
				updated++;
			}
			apply(l, req);
			toSave.add(l);
		}
		landmarks.saveAll(toSave);
		return new LandmarkDtos.ImportResult(requests.size(), created, updated, unchanged);
	}

	// ── Helpers ──────────────────────────────────────────────────────────────

	private Query query(Filter f, boolean byRelevance) {
		Criteria criteria = new Criteria();
		if (f.category() != null) {
			criteria = criteria.and("category").is(f.category());
		}
		if (f.zone() != null && !f.zone().isBlank()) {
			criteria = criteria.and("zoneKey").is(NameKey.of(f.zone()));
		}
		if (f.unesco() != null) {
			criteria = criteria.and("unesco").is(f.unesco());
		}
		if (f.near() != null) {
			criteria = criteria.and("location").withinSphere(
					new Circle(new Point(f.near()[1], f.near()[0]), f.radiusKm() / EARTH_RADIUS_KM));
		}
		if (f.q() != null && !f.q().isBlank()) {
			TextQuery text = TextQuery.queryText(TextCriteria.forDefaultLanguage().matching(f.q().trim()));
			if (byRelevance) {
				text.sortByScore();
			}
			return text.addCriteria(criteria);
		}
		return Query.query(criteria);
	}

	private Optional<Landmark> findById(String id) {
		return id == null || !ObjectId.isValid(id) ? Optional.empty() : landmarks.findById(id);
	}

	private Landmark save(Landmark l) {
		landmarks.findByNameKeyAndZoneKey(l.getNameKey(), l.getZoneKey())
			.filter(other -> !other.getId().equals(l.getId()))
			.ifPresent(other -> {
				throw exists();
			});
		try {
			return landmarks.save(l);
		}
		catch (DuplicateKeyException ex) {
			throw exists();
		}
		catch (OptimisticLockingFailureException ex) {
			throw new AppException(ErrorCode.CONFLICT, "The landmark changed meanwhile: reload it and try again");
		}
	}

	private static void apply(Landmark l, LandmarkDtos.Request req) {
		l.setName(req.name().strip());
		l.setDescription(blankToNull(req.description()));
		l.setCategory(req.category());
		l.setZone(req.zone().strip());
		l.setPosition(req.latitude(), req.longitude());
		l.setEntryFee(req.entryFee() == null ? 0 : req.entryFee());
		l.setUnesco(Boolean.TRUE.equals(req.unesco()));
		l.setHistoricalPeriod(blankToNull(req.historicalPeriod()));
		l.setArchitecturalNotes(blankToNull(req.architecturalNotes()));
		l.setIntangibleHeritage(blankToNull(req.intangibleHeritage()));
	}

	/** On an update, the optional columns the file leaves out keep the landmark's values. */
	private static LandmarkDtos.Request keepMissing(LandmarkDtos.Request r, Landmark l, Set<String> columns) {
		return new LandmarkDtos.Request(r.name(), columns.contains("description") ? r.description() : l.getDescription(),
				r.category(), r.zone(), r.latitude(), r.longitude(),
				columns.contains("entry_price_mad") ? r.entryFee() : Long.valueOf(l.getEntryFee()),
				columns.contains("unesco") ? r.unesco() : Boolean.valueOf(l.isUnesco()),
				columns.contains("historical_period") ? r.historicalPeriod() : l.getHistoricalPeriod(),
				columns.contains("architectural_notes") ? r.architecturalNotes() : l.getArchitecturalNotes(),
				columns.contains("intangible_heritage") ? r.intangibleHeritage() : l.getIntangibleHeritage());
	}

	private static boolean same(Landmark l, LandmarkDtos.Request req) {
		return l.getName().equals(req.name().strip()) && l.getZone().equals(req.zone().strip())
				&& Objects.equals(l.getDescription(), blankToNull(req.description()))
				&& l.getCategory() == req.category() && l.getLatitude() == req.latitude()
				&& l.getLongitude() == req.longitude()
				&& l.getEntryFee() == (req.entryFee() == null ? 0 : req.entryFee())
				&& l.isUnesco() == Boolean.TRUE.equals(req.unesco())
				&& Objects.equals(l.getHistoricalPeriod(), blankToNull(req.historicalPeriod()))
				&& Objects.equals(l.getArchitecturalNotes(), blankToNull(req.architecturalNotes()))
				&& Objects.equals(l.getIntangibleHeritage(), blankToNull(req.intangibleHeritage()));
	}

	private static String key(String name, String zone) {
		return NameKey.of(name) + "|" + NameKey.of(zone);
	}

	private static byte[] bytesOf(MultipartFile file) {
		if (file == null || file.isEmpty()) {
			throw UserService.invalidField("file", "A CSV file is required (multipart field file)");
		}
		if (file.getSize() > ImageFile.MAX_BYTES) {
			throw new AppException(ErrorCode.UPLOAD_TOO_LARGE);
		}
		try {
			return file.getBytes();
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
	}

	private static AppException importError(Map<Integer, String> errors, int total) {
		Map<String, String> lines = new LinkedHashMap<>();
		errors.entrySet().stream().limit(MAX_REPORTED_ERRORS)
			.forEach(e -> lines.put(String.valueOf(e.getKey()), e.getValue()));
		return new AppException(ErrorCode.LANDMARK_IMPORT_INVALID,
				total == 1 ? "1 line is wrong: nothing was imported" : total + " lines are wrong: nothing was imported",
				Map.of("lines", lines, "errorCount", total));
	}

	private static String blankToNull(String s) {
		return s == null || s.isBlank() ? null : s.strip();
	}

	private static AppException exists() {
		return new AppException(ErrorCode.LANDMARK_EXISTS, "A landmark with this name already exists in this zone");
	}

	static AppException notFound() {
		return new AppException(ErrorCode.NOT_FOUND, "Landmark not found");
	}
}
