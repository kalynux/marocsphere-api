package ma.marocsphere.modules.stats.services;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.database.Collections;
import ma.marocsphere.modules.bookings.models.ReservationStatus;
import ma.marocsphere.modules.catalog.services.ProductService;
import ma.marocsphere.modules.experiences.services.ExperienceService;
import ma.marocsphere.modules.guides.models.CertificationStatus;
import ma.marocsphere.modules.stats.dto.StatsDtos;
import ma.marocsphere.modules.users.models.UserStatus;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.stereotype.Service;

/**
 * The platform statistics (3.10, D-65): one call for the admin and data dashboards, counted in the
 * database (the legacy dashboards downloaded every account to draw their charts). Nothing is
 * stored or cached: each call counts again. A published product or experience is one visitors see:
 * the marketplace's own rule, not the status alone. The money is in {@link MoneyStatsService}.
 */
@Service
public class StatsService {

	static final int TOP = 10;

	/** Every role but DEVELOPER: the developers do not appear in the platform's figures. */
	static final List<Role> COUNTED = Arrays.stream(Role.values()).filter(r -> r != Role.DEVELOPER).toList();

	private final MongoTemplate mongo;
	private final Clock clock;

	public StatsService(MongoTemplate mongo, Clock clock) {
		this.mongo = mongo;
		this.clock = clock;
	}

	public StatsDtos.Stats stats() {
		Instant now = clock.instant();
		return new StatsDtos.Stats(now, accounts(now), marketplace(), bookings(), breakdowns());
	}

	private List<StatsDtos.RoleCount> accounts(Instant now) {
		Map<String, long[]> byRole = new HashMap<>();
		for (Document d : aggregate(Collections.USERS, List.of(
				new Document("$match", new Document("status", new Document("$ne", UserStatus.CLOSED.name()))),
				new Document("$group", new Document("_id", new Document("role", "$role").append("status", "$status"))
					.append("n", new Document("$sum", 1)))))) {
			Document id = d.get("_id", Document.class);
			long[] c = byRole.computeIfAbsent(id.getString("role"), k -> new long[3]);
			long n = number(d.get("n"));
			c[0] += n;
			if (UserStatus.ENABLED.name().equals(id.getString("status"))) {
				c[1] += n;
			}
			else if (UserStatus.SUSPENDED.name().equals(id.getString("status"))) {
				c[2] += n;
			}
		}
		Map<String, Long> fresh = new HashMap<>();
		for (Document d : aggregate(Collections.USERS, List.of(
				new Document("$match", new Document("status", new Document("$ne", UserStatus.CLOSED.name()))
					.append("createdAt", new Document("$gte", Date.from(now.minus(Duration.ofDays(30)))))),
				new Document("$group", new Document("_id", "$role").append("n", new Document("$sum", 1)))))) {
			fresh.put(d.getString("_id"), number(d.get("n")));
		}
		List<StatsDtos.RoleCount> out = new ArrayList<>();
		for (Role r : COUNTED) {
			long[] c = byRole.getOrDefault(r.name(), new long[3]);
			out.add(new StatsDtos.RoleCount(r, c[0], c[1], c[2], fresh.getOrDefault(r.name(), 0L)));
		}
		return out;
	}

	private StatsDtos.Marketplace marketplace() {
		return new StatsDtos.Marketplace(
				count(Collections.ARTISANS, new Document("accountEnabled", true)),
				count(Collections.GUIDES, new Document("certificationStatus", CertificationStatus.CERTIFIED.name())),
				count(Collections.GUIDES, new Document("accountEnabled", true).append("available", true)
					.append("certificationStatus", CertificationStatus.CERTIFIED.name())),
				count(Collections.PRODUCTS, filter(ProductService.publicCriteria())),
				count(Collections.EXPERIENCES, filter(ExperienceService.publicCriteria())),
				count(Collections.LANDMARKS, new Document()),
				count(Collections.COOPERATIVES, new Document()));
	}

	private StatsDtos.Bookings bookings() {
		Map<String, Long> byStatus = new LinkedHashMap<>();
		for (ReservationStatus s : ReservationStatus.values()) {
			byStatus.put(s.name(), 0L);
		}
		long total = 0;
		for (Document d : aggregate(Collections.RESERVATIONS,
				List.of(new Document("$group", new Document("_id", "$status").append("n", new Document("$sum", 1)))))) {
			long n = number(d.get("n"));
			total += n;
			byStatus.merge(String.valueOf(d.get("_id")), n, Long::sum);
		}
		return new StatsDtos.Bookings(total, byStatus);
	}

	private StatsDtos.Breakdowns breakdowns() {
		return new StatsDtos.Breakdowns(
				top(Collections.GUIDES, new Document("accountEnabled", true), "languages", true),
				top(Collections.ARTISANS, new Document("accountEnabled", true), "craftCategory", false),
				top(Collections.USERS, new Document("role", Role.CLIENT.name())
					.append("status", new Document("$ne", UserStatus.CLOSED.name())), "nationality", false),
				top(Collections.PRODUCTS, filter(ProductService.publicCriteria()), "category", false),
				top(Collections.EXPERIENCES, filter(ExperienceService.publicCriteria()), "category", false));
	}

	/** The {@value #TOP} most frequent values of {@code field}, empty and missing ones left out. */
	private List<StatsDtos.Count> top(String collection, Document match, String field, boolean array) {
		List<Bson> pipeline = new ArrayList<>();
		pipeline.add(new Document("$match", match));
		if (array) {
			pipeline.add(new Document("$unwind", "$" + field));
		}
		pipeline.add(new Document("$match", new Document(field, new Document("$nin", Arrays.asList(null, "")))));
		pipeline.add(new Document("$group", new Document("_id", "$" + field).append("n", new Document("$sum", 1))));
		pipeline.add(new Document("$sort", new Document("n", -1).append("_id", 1)));
		pipeline.add(new Document("$limit", TOP));
		return aggregate(collection, pipeline).stream()
			.map(d -> new StatsDtos.Count(String.valueOf(d.get("_id")), number(d.get("n"))))
			.toList();
	}

	private List<Document> aggregate(String collection, List<? extends Bson> pipeline) {
		return mongo.getCollection(collection).aggregate(pipeline).into(new ArrayList<>());
	}

	private long count(String collection, Document filter) {
		return mongo.getCollection(collection).countDocuments(filter);
	}

	/** A module's own rule, as the driver takes it (enums by name). */
	private Document filter(Criteria criteria) {
		return (Document) mongo.getConverter().convertToMongoType(criteria.getCriteriaObject());
	}

	private static long number(Object n) {
		return n instanceof Number num ? num.longValue() : 0L;
	}
}
