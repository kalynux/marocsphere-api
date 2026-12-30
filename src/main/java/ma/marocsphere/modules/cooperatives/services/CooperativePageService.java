package ma.marocsphere.modules.cooperatives.services;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.UnaryOperator;

import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.core.images.ImageView;
import ma.marocsphere.core.images.Photo;
import ma.marocsphere.core.images.Photos;
import ma.marocsphere.core.text.NameKey;
import ma.marocsphere.modules.artisans.models.Artisan;
import ma.marocsphere.modules.artisans.models.Craft;
import ma.marocsphere.modules.cooperatives.dto.CooperativePageDtos;
import ma.marocsphere.modules.cooperatives.models.Cooperative;
import ma.marocsphere.modules.cooperatives.models.CooperativePage;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * The cooperatives' pages on the site (D-211). Staff write them, note the papers the cooperative shows and say which
 * ones they read; a page is on the site only once published, so that a name typed at sign-up never makes one.
 */
@Service
public class CooperativePageService {

	/** A paper is valid until the end of its last day in Morocco. */
	private static final ZoneId MOROCCO = ZoneId.of("Africa/Casablanca");

	static final int MAX_LICENCES = 20;

	private final CooperativeService cooperatives;
	private final MongoTemplate mongo;
	private final Photos photos;
	private final Clock clock;

	public CooperativePageService(CooperativeService cooperatives, MongoTemplate mongo, Photos photos, Clock clock) {
		this.cooperatives = cooperatives;
		this.mongo = mongo;
		this.photos = photos;
		this.clock = clock;
	}

	// ── The site ─────────────────────────────────────────────────────────────

	public static Criteria publicCriteria() {
		return Criteria.where("publishedAt").ne(null);
	}

	/** {@code q}: a part of the name, whatever its case and accents. */
	public Page<CooperativePageDtos.Card> publicPage(String q, Craft craft, Pageable pageable) {
		Criteria criteria = publicCriteria();
		String key = NameKey.of(q);
		if (!key.isEmpty()) {
			criteria = criteria.and("nameKey").regex(key);
		}
		if (craft != null) {
			criteria = criteria.and("page.crafts").is(craft);
		}
		Query count = Query.query(criteria);
		List<Cooperative> found = mongo.find(Query.query(criteria).with(pageable), Cooperative.class);
		Map<String, Long> artisans = publicArtisans(found);
		return PageableExecutionUtils.getPage(
				found.stream().map(c -> card(c, artisans.getOrDefault(c.getId(), 0L))).toList(), pageable,
				() -> mongo.count(count, Cooperative.class));
	}

	public CooperativePageDtos.Page publicView(String id) {
		Cooperative c = requirePublished(id);
		CooperativePageDtos.Card card = card(c, publicArtisans(List.of(c)).getOrDefault(id, 0L));
		LocalDate today = today();
		return new CooperativePageDtos.Page(card.id(), card.name(), card.city(), card.story(), card.crafts(), card.cover(),
				card.location(), card.artisanCount(), card.verified(), c.getPage().foundedYear(), c.getPage().memberCount(),
				c.getPage().contact(),
				c.getLicences()
					.stream()
					.map(l -> new CooperativePageDtos.LicenceView(l.kind(), l.name(), l.number(), l.issuer(), l.expiresOn(),
							l.state(today), l.verifiedAt()))
					.toList());
	}

	public Cooperative requirePublished(String id) {
		return cooperatives.findById(id).filter(Cooperative::isPublished).orElseThrow(CooperativePageService::notFound);
	}

	// ── Staff ────────────────────────────────────────────────────────────────

	public CooperativePageDtos.StaffPage staffView(String id) {
		return staffView(cooperatives.require(id));
	}

	private CooperativePageDtos.StaffPage staffView(Cooperative c) {
		LocalDate today = today();
		return new CooperativePageDtos.StaffPage(c.getId(), c.getName(), c.getCity(), c.getCreatedByUserId(),
				cooperatives.artisanCounts(List.of(c.getId())).getOrDefault(c.getId(), 0L), c.getCreatedAt(), c.getPage(),
				cover(c),
				c.getLicences()
					.stream()
					.map(l -> new CooperativePageDtos.StaffLicence(l.id(), l.kind(), l.name(), l.number(), l.issuer(),
							l.expiresOn(), l.state(today), l.verifiedAt(), l.verifiedByUserId()))
					.toList(),
				c.getPublishedAt(), missing(c.getCity(), c.getPage()));
	}

	public CooperativePageDtos.StaffPage write(String id, CooperativePageDtos.PageRequest req) {
		Cooperative c = cooperatives.require(id);
		CooperativePageDtos.StoryRequest story = req.story();
		CooperativePageDtos.PointRequest at = req.location();
		CooperativePage page = new CooperativePage(
				story == null ? null
						: new CooperativePage.Texts(story.fr().trim(), story.en().trim(), story.ar().trim()),
				req.crafts() == null ? List.of() : req.crafts().stream().distinct().toList(), req.foundedYear(),
				req.memberCount(),
				new CooperativePage.Contact(blankToNull(req.phone()), blankToNull(req.email()), blankToNull(req.website())),
				at == null ? null : new CooperativePage.Point(at.latitude(), at.longitude()));
		if (c.isPublished()) {
			requireComplete(c.getCity(), page);
		}
		return staffView(change(id, new Update().set("page", page), true));
	}

	public CooperativePageDtos.StaffPage publish(String id) {
		Cooperative c = cooperatives.require(id);
		requireComplete(c.getCity(), c.getPage());
		return staffView(c.isPublished() ? c : change(id, new Update().set("publishedAt", clock.instant()), true));
	}

	public CooperativePageDtos.StaffPage unpublish(String id) {
		return staffView(change(id, new Update().unset("publishedAt"), true));
	}

	public CooperativePageDtos.StaffPage setCover(String id, MultipartFile file) {
		Photo cover = photos.store("cooperatives/" + cooperatives.require(id).getId(), file);
		Cooperative before;
		try {
			before = change(id, new Update().set("cover", cover), false);
		}
		catch (RuntimeException ex) {
			photos.deleteQuietly(cover);
			throw ex;
		}
		deleteCover(before);
		return staffView(id);
	}

	public CooperativePageDtos.StaffPage removeCover(String id) {
		deleteCover(change(id, new Update().unset("cover"), false));
		return staffView(id);
	}

	public CooperativePageDtos.StaffPage addLicence(String id, CooperativePageDtos.LicenceRequest req) {
		return changeLicences(id, licences -> {
			if (licences.size() >= MAX_LICENCES) {
				throw new AppException(ErrorCode.COOPERATIVE_LICENCE_LIMIT_REACHED);
			}
			List<CooperativePage.Licence> all = new ArrayList<>(licences);
			all.add(new CooperativePage.Licence(new ObjectId().toHexString(), req.kind(), req.name().trim(),
					blankToNull(req.number()), blankToNull(req.issuer()), req.expiresOn(), null, null));
			return all;
		});
	}

	/** {@code staffUserId} read the paper; null: nobody did after all. */
	public CooperativePageDtos.StaffPage verifyLicence(String id, String licenceId, String staffUserId) {
		return changeLicences(id, licences -> {
			requireLicence(licences, licenceId);
			return licences.stream()
				.map(l -> !l.id().equals(licenceId) ? l
						: new CooperativePage.Licence(l.id(), l.kind(), l.name(), l.number(), l.issuer(), l.expiresOn(),
								staffUserId == null ? null : clock.instant(), staffUserId))
				.toList();
		});
	}

	public CooperativePageDtos.StaffPage removeLicence(String id, String licenceId) {
		return changeLicences(id, licences -> {
			requireLicence(licences, licenceId);
			return licences.stream().filter(l -> !l.id().equals(licenceId)).toList();
		});
	}

	// ── Helpers ──────────────────────────────────────────────────────────────

	private CooperativePageDtos.StaffPage changeLicences(String id, UnaryOperator<List<CooperativePage.Licence>> change) {
		List<CooperativePage.Licence> licences = change.apply(cooperatives.require(id).getLicences());
		return staffView(change(id, new Update().set("licences", licences), true));
	}

	private static void requireLicence(List<CooperativePage.Licence> licences, String licenceId) {
		if (licences.stream().noneMatch(l -> l.id().equals(licenceId))) {
			throw new AppException(ErrorCode.NOT_FOUND, "Licence not found");
		}
	}

	static void requireComplete(String city, CooperativePage page) {
		List<String> missing = missing(city, page);
		if (!missing.isEmpty()) {
			throw new AppException(ErrorCode.COOPERATIVE_NOT_PUBLISHABLE,
					ErrorCode.COOPERATIVE_NOT_PUBLISHABLE.defaultMessage(), Map.of("missing", missing));
		}
	}

	private static List<String> missing(String city, CooperativePage page) {
		List<String> missing = new ArrayList<>();
		if (city == null) {
			missing.add("city");
		}
		if (page == null || page.story() == null) {
			missing.add("story");
		}
		return missing;
	}

	/** One atomic update. {@code after} false: the cooperative as it was before it. */
	private Cooperative change(String id, Update update, boolean after) {
		return Optional.ofNullable(mongo.findAndModify(Query.query(Criteria.where("_id").is(cooperatives.require(id).getId())),
				update.set("updatedAt", clock.instant()), FindAndModifyOptions.options().returnNew(after), Cooperative.class))
			.orElseThrow(CooperativePageService::notFound);
	}

	private void deleteCover(Cooperative before) {
		if (before.getCover() != null) {
			photos.deleteQuietly(before.getCover());
		}
	}

	private CooperativePageDtos.Card card(Cooperative c, long artisans) {
		LocalDate today = today();
		return new CooperativePageDtos.Card(c.getId(), c.getName(), c.getCity(), c.getPage().story(), c.getPage().crafts(),
				cover(c), c.getPage().location(), artisans,
				c.getLicences().stream().anyMatch(l -> l.state(today) == CooperativePage.LicenceState.VERIFIED));
	}

	private ImageView.Sizes cover(Cooperative c) {
		return c.getCover() == null ? null : photos.view(c.getCover());
	}

	/** How many of its artisans visitors can see. */
	private Map<String, Long> publicArtisans(List<Cooperative> list) {
		Map<String, Long> counts = new HashMap<>();
		mongo.aggregate(Aggregation.newAggregation(Artisan.class,
				Aggregation.match(Criteria.where("accountEnabled").is(true)
					.and("cooperativeId").in(list.stream().map(Cooperative::getId).toList())),
				Aggregation.group("cooperativeId").count().as("n")), Artisan.class, Document.class)
			.forEach(d -> counts.put(d.get("_id").toString(), ((Number) d.get("n")).longValue()));
		return counts;
	}

	private LocalDate today() {
		return LocalDate.ofInstant(clock.instant(), MOROCCO);
	}

	private static String blankToNull(String s) {
		return s == null || s.isBlank() ? null : s.trim();
	}

	private static AppException notFound() {
		return new AppException(ErrorCode.NOT_FOUND, "Cooperative not found");
	}
}
