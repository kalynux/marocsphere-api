package ma.marocsphere.modules.passports.services;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.modules.artisans.models.Artisan;
import ma.marocsphere.modules.artisans.services.ArtisanService;
import ma.marocsphere.modules.bookings.services.SlotCalculator;
import ma.marocsphere.modules.catalog.models.Product;
import ma.marocsphere.modules.catalog.services.ProductService;
import ma.marocsphere.modules.passports.dto.PassportDtos;
import ma.marocsphere.modules.passports.models.Passport;
import ma.marocsphere.modules.passports.models.PassportFact;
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
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.stereotype.Service;

/**
 * The passports of the objects (D-215), written by staff with the artisan. "Verified" is a thing someone of the team saw on
 * a day: it falls with the words it was about.
 */
@Service
public class PassportService {

	private static final int TRIES = 5;

	private final MongoTemplate mongo;
	private final ProductService products;
	private final ArtisanService artisans;
	private final UserService users;
	private final Clock clock;

	public PassportService(MongoTemplate mongo, ProductService products, ArtisanService artisans, UserService users,
			Clock clock) {
		this.mongo = mongo;
		this.products = products;
		this.artisans = artisans;
		this.users = users;
		this.clock = clock;
	}

	// ── The site ─────────────────────────────────────────────────────────────

	/** On the site: published, and the artisan's account is open. */
	public Passport requirePublic(int number) {
		return findPublic(number).orElseThrow(PassportService::notFound);
	}

	public Optional<Passport> findPublic(int number) {
		return Optional
			.ofNullable(mongo.findOne(Query.query(Criteria.where("number").is(number).and("publishedAt").ne(null)), Passport.class))
			.filter(this::isShown);
	}

	/** Those of the objects sold as this product, the last one first. */
	public List<Passport> publicOf(String productId) {
		return mongo
			.find(Query.query(Criteria.where("productId").is(new ObjectId(UserService.validId(productId, "productId")))
				.and("publishedAt")
				.ne(null)).with(Sort.by(Sort.Direction.DESC, "number")).limit(12), Passport.class)
			.stream()
			.filter(this::isShown)
			.toList();
	}

	private boolean isShown(Passport p) {
		Artisan a = artisans.findByIds(List.of(p.getArtisanId())).get(p.getArtisanId());
		return a != null && a.isAccountEnabled();
	}

	// ── Staff ────────────────────────────────────────────────────────────────

	/** The last number first. {@code q}: a number, or a part of the name. */
	public Page<Passport> staffPage(String q, Boolean published, Pageable paging) {
		Criteria criteria = new Criteria();
		String text = q == null ? "" : q.strip();
		if (text.matches("\\d{1,9}")) {
			criteria = criteria.and("number").is(Integer.parseInt(text));
		}
		else if (!text.isEmpty()) {
			criteria = criteria.and("name")
				.regex(Pattern.compile(Pattern.quote(text), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE));
		}
		if (published != null) {
			criteria = published ? criteria.and("publishedAt").ne(null) : criteria.and("publishedAt").is(null);
		}
		Query query = Query.query(criteria);
		List<Passport> found = mongo.find(Query.of(query).with(paging), Passport.class);
		return PageableExecutionUtils.getPage(found, paging, () -> mongo.count(query, Passport.class));
	}

	public Passport require(String id) {
		Passport p = id != null && ObjectId.isValid(id) ? mongo.findById(id, Passport.class) : null;
		if (p == null) {
			throw notFound();
		}
		return p;
	}

	/** With the next number. Two people may ask at once: the unique index decides, the other tries the next one. */
	public Passport create(String staffUserId, PassportDtos.CreateRequest req) {
		Product product = products.require(req.productId());
		List<PassportFact> facts = facts(staffUserId, List.of(), req.passport());
		for (int i = 1;; i++) {
			Passport last = mongo.findOne(new Query().with(Sort.by(Sort.Direction.DESC, "number")).limit(1), Passport.class);
			Passport passport = new Passport(last == null ? 1 : last.getNumber() + 1, product.getId(), product.getArtisanId());
			write(passport, req.passport(), facts);
			try {
				return mongo.insert(passport);
			}
			catch (DuplicateKeyException ex) {
				if (i == TRIES) {
					throw ex;
				}
			}
		}
	}

	public Passport update(String staffUserId, String id, PassportDtos.PassportRequest req) {
		Passport passport = require(id);
		write(passport, req, facts(staffUserId, passport.getFacts(), req));
		if (passport.getPublishedAt() != null && !passport.isComplete()) {
			throw new AppException(ErrorCode.PASSPORT_INCOMPLETE);
		}
		return save(passport);
	}

	public Passport publish(String id) {
		Passport passport = require(id);
		if (!passport.isComplete()) {
			throw new AppException(ErrorCode.PASSPORT_INCOMPLETE);
		}
		if (passport.getPublishedAt() == null) {
			passport.setPublishedAt(clock.instant());
		}
		return save(passport);
	}

	/** Off the site, when the artisan asks or when it was wrong. The number stays its own. */
	public Passport withdraw(String id) {
		Passport passport = require(id);
		passport.setPublishedAt(null);
		return save(passport);
	}

	/** A closed account leaves no name (D-38). */
	@EventListener
	public void onAccountEnabledChanged(AccountEnabledChanged event) {
		if (event.role() != Role.ARTISAN || event.enabled()
				|| users.findById(event.userId()).map(User::getStatus).orElse(null) != UserStatus.CLOSED) {
			return;
		}
		artisans.findByUserId(event.userId())
			.ifPresent(a -> mongo.find(Query.query(Criteria.where("artisanId").is(new ObjectId(a.getId()))), Passport.class)
				.forEach(p -> {
					p.write(p.getName(), p.isUniquePiece(),
							p.getFacts().stream().filter(f -> f.kind() != PassportFact.Kind.MAKER).toList(), null, null);
					p.setPublishedAt(null);
					mongo.save(p);
				}));
	}

	// ── Helpers ──────────────────────────────────────────────────────────────

	private static void write(Passport passport, PassportDtos.PassportRequest req, List<PassportFact> facts) {
		String words = req.words() == null || req.words().isBlank() ? null : req.words().strip();
		passport.write(req.name().strip(), req.uniquePiece(), facts, words, req.nameAgreedOn());
	}

	/** A fact whose words change is no longer verified, unless someone saw it again: another day. */
	private List<PassportFact> facts(String staffUserId, List<PassportFact> before, PassportDtos.PassportRequest req) {
		notLater("nameAgreedOn", req.nameAgreedOn());
		Map<PassportFact.Kind, PassportFact> was = before.stream()
			.collect(Collectors.toMap(PassportFact::kind, Function.identity()));
		if (req.facts().stream().map(PassportDtos.FactRequest::kind).distinct().count() != req.facts().size()) {
			throw UserService.invalidField("facts", "Each kind of fact once");
		}
		return req.facts().stream().sorted(Comparator.comparing(PassportDtos.FactRequest::kind)).map(f -> {
			notLater("facts", f.declaredOn());
			notLater("facts", f.verifiedOn());
			String value = f.value().strip();
			PassportFact old = was.get(f.kind());
			boolean sameDay = old != null && f.verifiedOn() != null && f.verifiedOn().equals(old.verifiedOn());
			if (sameDay && old.value().equals(value)) {
				return new PassportFact(f.kind(), value, f.declaredOn(), old.verifiedOn(), old.verifiedBy());
			}
			LocalDate verifiedOn = sameDay ? null : f.verifiedOn();
			return new PassportFact(f.kind(), value, f.declaredOn(), verifiedOn, verifiedOn == null ? null : staffUserId);
		}).toList();
	}

	private void notLater(String field, LocalDate day) {
		if (day != null && day.isAfter(LocalDate.ofInstant(clock.instant(), SlotCalculator.ZONE))) {
			throw UserService.invalidField(field, "Not a day to come");
		}
	}

	private Passport save(Passport passport) {
		try {
			return mongo.save(passport);
		}
		catch (OptimisticLockingFailureException ex) {
			throw new AppException(ErrorCode.CONFLICT, "The passport changed meanwhile: reload it and try again");
		}
	}

	private static AppException notFound() {
		return new AppException(ErrorCode.NOT_FOUND, "Passport not found");
	}
}
