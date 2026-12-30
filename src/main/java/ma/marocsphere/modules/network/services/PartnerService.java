package ma.marocsphere.modules.network.services;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.core.text.NameKey;
import ma.marocsphere.modules.auth.services.LinkTokens;
import ma.marocsphere.modules.bookings.services.SlotCalculator;
import ma.marocsphere.modules.cooperatives.models.Cooperative;
import ma.marocsphere.modules.network.dto.NetworkDtos;
import ma.marocsphere.modules.network.models.Partner;
import ma.marocsphere.modules.network.models.PartnerApplication;
import ma.marocsphere.modules.network.models.PartnerKind;
import ma.marocsphere.modules.users.services.UserService;
import org.bson.types.ObjectId;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.stereotype.Service;

/** The partners themselves: their codes, their private links, their papers (D-216). */
@Service
public class PartnerService {

	private static final int TRIES = 5;

	private final MongoTemplate mongo;
	private final Clock clock;

	public PartnerService(MongoTemplate mongo, Clock clock) {
		this.mongo = mongo;
		this.clock = clock;
	}

	/** Whose private link this is. */
	public Partner requireKey(String key) {
		Partner p = key == null || key.isBlank() ? null
				: mongo.findOne(Query.query(Criteria.where("keyHash").is(LinkTokens.hash(key.strip()))), Partner.class);
		if (p == null || !p.isActive()) {
			throw new AppException(ErrorCode.NETWORK_KEY_INVALID);
		}
		return p;
	}

	/** Who sends travellers with this code; empty when nobody does, or not any more. */
	public Optional<Partner> proposer(String code) {
		return code == null || code.isBlank() ? Optional.empty()
				: Optional
					.ofNullable(mongo.findOne(
							Query.query(Criteria.where("code").is(code.strip().toUpperCase(Locale.ROOT))), Partner.class))
					.filter(p -> p.isActive() && p.getKind().proposes());
	}

	public Map<String, Partner> findByIds(Collection<String> ids) {
		List<String> known = ids.stream().filter(Objects::nonNull).distinct().toList();
		return known.isEmpty() ? Map.of()
				: mongo.find(Query.query(Criteria.where("_id").in(known)), Partner.class)
					.stream()
					.collect(Collectors.toMap(Partner::getId, Function.identity()));
	}

	public Partner require(String id) {
		Partner p = id != null && ObjectId.isValid(id) ? mongo.findById(id, Partner.class) : null;
		if (p == null) {
			throw new AppException(ErrorCode.NOT_FOUND, "Partner not found");
		}
		return p;
	}

	/** Both may be null. {@code q}: a part of the name, the city or the code. */
	public Page<Partner> page(String q, PartnerKind kind, Pageable paging) {
		Criteria c = kind == null ? new Criteria() : Criteria.where("kind").is(kind);
		if (q != null && !q.isBlank()) {
			Pattern words = Pattern.compile(Pattern.quote(q.strip()), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
			c = c.orOperator(Criteria.where("name").regex(words), Criteria.where("city").regex(words),
					Criteria.where("code").regex(words));
		}
		Query query = Query.query(c);
		return PageableExecutionUtils.getPage(mongo.find(Query.of(query).with(paging), Partner.class), paging,
				() -> mongo.count(query, Partner.class));
	}

	/** With the next code of its kind and city. Two at once: the unique index decides, the other takes the next. */
	public Partner create(String staffUserId, NetworkDtos.NewPartner req) {
		String cooperativeId = req.kind() == PartnerKind.COOPERATIVE ? requireCooperative(req.cooperativeId()) : null;
		String city = NameKey.of(req.partner().city()).toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]+", "");
		String start = req.kind().prefix() + "-" + (city.isEmpty() ? "MAROC" : city.substring(0, Math.min(20, city.length())))
				+ "-";
		for (int i = 1;; i++) {
			int last = mongo.find(Query.query(Criteria.where("code").regex("^" + start + "\\d+$")), Partner.class)
				.stream()
				.mapToInt(p -> Integer.parseInt(p.getCode().substring(start.length())))
				.max()
				.orElse(0);
			Partner p = new Partner(req.kind(), start + String.format(Locale.ROOT, "%03d", last + 1));
			p.setCooperativeId(cooperativeId);
			write(p, staffUserId, req.partner());
			try {
				return mongo.insert(p);
			}
			catch (DuplicateKeyException ex) {
				if (i == TRIES) {
					throw ex;
				}
			}
		}
	}

	private String requireCooperative(String id) {
		if (id == null || !ObjectId.isValid(id)
				|| !mongo.exists(Query.query(Criteria.where("_id").is(id)), Cooperative.class)) {
			throw UserService.invalidField("cooperativeId", "Which cooperative of the site is it?");
		}
		return id;
	}

	// ── Those who ask ────────────────────────────────────────────────────────

	public void apply(NetworkDtos.ApplicationRequest req) {
		mongo.insert(new PartnerApplication(req.kind(), req.name().strip(), req.city().strip(), req.contact().strip(),
				req.kind() == PartnerKind.AGENCY ? blankToNull(req.licenceNumber()) : null, blankToNull(req.message()),
				clock.instant()));
	}

	public Page<PartnerApplication> applications(Pageable paging) {
		return PageableExecutionUtils.getPage(mongo.find(new Query().with(paging), PartnerApplication.class), paging,
				() -> mongo.count(new Query(), PartnerApplication.class));
	}

	/** They become a partner. A licence they wrote is not a licence somebody saw. */
	public Partner accept(String staffUserId, String id, String cooperativeId) {
		PartnerApplication a = requireApplication(id);
		Partner p = create(staffUserId, new NetworkDtos.NewPartner(a.getKind(), new NetworkDtos.PartnerRequest(a.getName(),
				a.getCity(), a.getContact(), a.getLicenceNumber(), null, null), cooperativeId));
		mongo.remove(a);
		return p;
	}

	public void decline(String id) {
		mongo.remove(requireApplication(id));
	}

	private PartnerApplication requireApplication(String id) {
		PartnerApplication a = ObjectId.isValid(id) ? mongo.findById(id, PartnerApplication.class) : null;
		if (a == null) {
			throw new AppException(ErrorCode.NOT_FOUND, "Application not found");
		}
		return a;
	}

	public Partner update(String staffUserId, String id, NetworkDtos.PartnerRequest req) {
		Partner p = require(id);
		write(p, staffUserId, req);
		return save(p);
	}

	/** A new private link: the one before stops working. */
	public String newKey(String id) {
		Partner p = require(id);
		String key = LinkTokens.create();
		p.setKey(LinkTokens.hash(key), clock.instant());
		save(p);
		return key;
	}

	/** Their link and their code stop working at once; what they did stays. */
	public Partner suspend(String id, String reason) {
		Partner p = require(id);
		p.suspend(clock.instant(), reason.strip());
		return save(p);
	}

	public Partner resume(String id) {
		Partner p = require(id);
		p.suspend(null, null);
		return save(p);
	}

	private void write(Partner p, String staffUserId, NetworkDtos.PartnerRequest req) {
		notLater("licenceVerifiedOn", req.licenceVerifiedOn());
		notLater("trainedOn", req.trainedOn());
		p.write(req.name().strip(), req.city().strip(), blankToNull(req.contact()));
		if (p.getKind() == PartnerKind.AGENCY) {
			String number = blankToNull(req.licenceNumber());
			if (number == null && req.licenceVerifiedOn() != null) {
				throw UserService.invalidField("licenceNumber", "Which licence was seen?");
			}
			boolean sameDay = req.licenceVerifiedOn() != null && req.licenceVerifiedOn().equals(p.getLicenceVerifiedOn());
			boolean same = sameDay && number.equals(p.getLicenceNumber());
			// Another number seen the same day as the old one: nobody saw it yet.
			LocalDate seen = sameDay && !same ? null : req.licenceVerifiedOn();
			p.setLicence(number, seen, seen == null ? null : same ? p.getLicenceVerifiedBy() : staffUserId);
		}
		if (p.getKind() == PartnerKind.ANIMATOR) {
			p.setTrainedOn(req.trainedOn());
		}
	}

	private void notLater(String field, LocalDate day) {
		if (day != null && day.isAfter(LocalDate.ofInstant(clock.instant(), SlotCalculator.ZONE))) {
			throw UserService.invalidField(field, "Not a day to come");
		}
	}

	private Partner save(Partner p) {
		try {
			return mongo.save(p);
		}
		catch (OptimisticLockingFailureException ex) {
			throw new AppException(ErrorCode.CONFLICT, "This partner changed meanwhile: reload and try again");
		}
	}

	private static String blankToNull(String s) {
		return s == null || s.isBlank() ? null : s.strip();
	}
}
