package ma.marocsphere.modules.reports.services;

import java.time.Clock;
import java.time.Instant;
import java.util.Set;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.modules.reports.dto.ReportDtos;
import ma.marocsphere.modules.reports.models.ReportCase;
import ma.marocsphere.modules.reports.models.ReportReason;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.services.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

/**
 * A client, an artisan or a guide reports what they see (P3.4, D-94): never their own item, and once per item until
 * staff decide. Each report joins the item's open case, or opens it.
 */
@Service
public class ReportService {

	static final Set<Role> REPORTERS = Set.of(Role.CLIENT, Role.ARTISAN, Role.GUIDE);

	private static final Logger log = LoggerFactory.getLogger(ReportService.class);

	private static final int MAX_ATTEMPTS = 10;

	private final MongoTemplate mongo;
	private final ReportedItems items;
	private final UserService users;
	private final Clock clock;

	public ReportService(MongoTemplate mongo, ReportedItems items, UserService users, Clock clock) {
		this.mongo = mongo;
		this.items = items;
		this.users = users;
		this.clock = clock;
	}

	public ReportCase.Report report(String userId, ReportDtos.NewReport req) {
		User reporter = users.requireById(userId);
		if (!REPORTERS.contains(reporter.getRole())) {
			throw new AppException(ErrorCode.AUTH_FORBIDDEN, "Only clients, artisans and guides report");
		}
		String note = req.note() == null || req.note().isBlank() ? null : req.note().trim();
		if (req.reason() == ReportReason.OTHER && note == null) {
			throw UserService.invalidField("note", "Say what is wrong");
		}
		ReportedItems.Item item = items.visibleTo(userId, req.itemType(), req.itemId().trim());
		if (userId.equals(item.ownerUserId())) {
			throw new AppException(ErrorCode.REPORT_NOT_ALLOWED);
		}
		// To the millisecond, as MongoDB keeps it.
		Instant now = Instant.ofEpochMilli(clock.millis());
		ReportCase.Report report = new ReportCase.Report(userId, reporter.getRole(), req.reason(), note, now);
		ReportCase joined = add(req, item, report);
		try {
			items.reported(joined);
		}
		catch (RuntimeException ex) {
			// The report is saved, and the next one tries again; until then staff see it in the queue.
			log.error("could not hide the item of the report case {} after its reports", joined.getId(), ex);
		}
		return report;
	}

	/**
	 * One atomic update: it joins the open case, or creates it. When this person is in it already, or it is full,
	 * nothing matches, so MongoDB tries to create a second open case and the unique index refuses.
	 */
	private ReportCase add(ReportDtos.NewReport req, ReportedItems.Item item, ReportCase.Report report) {
		Query joinable = openCase(req, item)
			.addCriteria(Criteria.where("reports.reporterUserId").ne(report.reporterUserId()))
			.addCriteria(Criteria.where("reports." + (ReportCase.MAX_REPORTS - 1)).exists(false));
		Update update = new Update().setOnInsert("ownerUserId", item.ownerUserId())
			.setOnInsert("firstReportedAt", report.createdAt())
			.max("lastReportedAt", report.createdAt())
			.push("reports", report);
		if (item.conversationId() != null) {
			update.setOnInsert("conversationId", item.conversationId());
		}
		if (!item.copy().equals(new ReportCase.Copy(null, null, null))) {
			update.addToSet("copies", item.copy());
		}
		for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
			try {
				return mongo.findAndModify(joinable, update,
						FindAndModifyOptions.options().upsert(true).returnNew(true), ReportCase.class);
			}
			catch (DuplicateKeyException ex) {
				ReportCase open = mongo.findOne(openCase(req, item), ReportCase.class);
				if (open == null) {
					continue; // Decided at this very moment: a new case.
				}
				if (open.getReports().stream().anyMatch(r -> report.reporterUserId().equals(r.reporterUserId()))) {
					throw new AppException(ErrorCode.REPORT_ALREADY_OPEN);
				}
				if (open.getReports().size() >= ReportCase.MAX_REPORTS) {
					throw new AppException(ErrorCode.REPORT_LIMIT_REACHED);
				}
				// Somebody else opened the case at the same moment: join it.
			}
		}
		throw new AppException(ErrorCode.CONFLICT, "Many people report this at the moment: try again");
	}

	private static Query openCase(ReportDtos.NewReport req, ReportedItems.Item item) {
		return Query.query(
				Criteria.where("itemType").is(req.itemType()).and("itemId").is(item.id()).and("open").is(true));
	}
}
