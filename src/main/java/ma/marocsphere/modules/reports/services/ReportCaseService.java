package ma.marocsphere.modules.reports.services;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import ma.marocsphere.core.auth.Permission;
import ma.marocsphere.core.database.Transactions;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.core.responses.PageQuery;
import ma.marocsphere.modules.messaging.models.Message;
import ma.marocsphere.modules.messaging.services.DirectConversationService;
import ma.marocsphere.modules.reports.events.ReportEvents;
import ma.marocsphere.modules.reports.models.ReportAction;
import ma.marocsphere.modules.reports.models.ReportCase;
import ma.marocsphere.modules.reports.models.ReportItemType;
import ma.marocsphere.modules.reports.models.ReportReason;
import ma.marocsphere.modules.staff.services.StaffAccess;
import ma.marocsphere.modules.users.services.UserService;
import org.bson.types.ObjectId;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.stereotype.Service;

/**
 * The staff side of the reports (P3.4, D-94). One decision closes the case, acts on the item or its owner's account
 * and tells everyone who reported it: all of it, or nothing. Hiding and suspending go through the services that own
 * them, and need the permission these actions have elsewhere.
 */
@Service
public class ReportCaseService {

	/** The copies, the notes and the reason are erased this long after the decision. */
	static final int KEPT_MONTHS = 12;

	private final MongoTemplate mongo;
	private final ReportedItems items;
	private final UserService users;
	private final DirectConversationService conversations;
	private final StaffAccess staff;
	private final Transactions transactions;
	private final ApplicationEventPublisher events;
	private final Clock clock;

	public ReportCaseService(MongoTemplate mongo, ReportedItems items, UserService users,
			DirectConversationService conversations, StaffAccess staff, Transactions transactions,
			ApplicationEventPublisher events, Clock clock) {
		this.mongo = mongo;
		this.items = items;
		this.users = users;
		this.conversations = conversations;
		this.staff = staff;
		this.transactions = transactions;
		this.events = events;
		this.clock = clock;
	}

	// ── Read ─────────────────────────────────────────────────────────────────

	public record Filter(boolean open, ReportItemType itemType, ReportReason reason, String ownerUserId) {
	}

	/** Open: the one that waits longest first. Decided: the last decision first. Without the texts. */
	public Page<ReportCase> page(Filter f, PageQuery paging) {
		Criteria c = f.open() ? Criteria.where("open").is(true) : Criteria.where("decision.at").ne(null);
		if (f.itemType() != null) {
			c = c.and("itemType").is(f.itemType());
		}
		if (f.reason() != null) {
			c = c.and("reports.reason").is(f.reason());
		}
		if (f.ownerUserId() != null) {
			c = c.and("ownerUserId").is(UserService.validId(f.ownerUserId(), "ownerUserId"));
		}
		Pageable pageable = paging.pageable(f.open() ? Sort.by("firstReportedAt", "_id")
				: Sort.by(Sort.Direction.DESC, "decision.at", "_id"));
		Query count = Query.query(c);
		Query query = Query.query(c).with(pageable);
		query.fields().exclude("copies.text", "reports.note");
		List<ReportCase> content = mongo.find(query, ReportCase.class);
		return PageableExecutionUtils.getPage(content, pageable, () -> mongo.count(count, ReportCase.class));
	}

	public ReportCase require(String id) {
		ReportCase found = id == null || !ObjectId.isValid(id) ? null : mongo.findById(id, ReportCase.class);
		if (found == null) {
			throw new AppException(ErrorCode.NOT_FOUND, "Report case not found");
		}
		return found;
	}

	/** The conversation around a reported message, while its case is open. Marks nothing as read; in the audit log. */
	public List<Message> messages(ReportCase c, String before, String after, Integer limit) {
		if (c.getItemType() != ReportItemType.MESSAGE) {
			throw new AppException(ErrorCode.NOT_FOUND, "This case is not about a message");
		}
		if (!c.isOpen()) {
			throw new AppException(ErrorCode.REPORT_CASE_DECIDED,
					"The conversation can only be read while the case is open");
		}
		staff.requireAudited(Permission.REPORTED_CONVERSATIONS_VIEW);
		return conversations.staffRead(c.getConversationId(), before, after, limit);
	}

	// ── Decide ───────────────────────────────────────────────────────────────

	public ReportCase dismiss(String staffUserId, String id, String reason) {
		ReportCase c = require(id);
		return decide(staffUserId, c, ReportAction.DISMISSED, reason, () -> items.dismissed(c));
	}

	/** Products, experiences, reviews and posts; the author reads {@code reason}. */
	public ReportCase hide(String staffUserId, String id, String reason) {
		ReportCase c = require(id);
		staff.require(ReportedItems.permissionToHide(c.getItemType()));
		return decide(staffUserId, c, ReportAction.HIDDEN, reason, () -> items.hide(c, staffUserId, reason.trim()));
	}

	/**
	 * The account of the item's owner; only staff read {@code reason}. One suspended or closed already stays as it is,
	 * with its own date and reason: only the case is closed.
	 */
	public ReportCase suspend(String staffUserId, String id, String reason) {
		staff.require(Permission.ACCOUNTS_SUSPEND);
		ReportCase c = require(id);
		return decide(staffUserId, c, ReportAction.SUSPENDED, reason, () -> {
			if (users.requireById(c.getOwnerUserId()).isEnabled()) {
				users.suspend(c.getOwnerUserId(), reason);
			}
		});
	}

	private ReportCase decide(String staffUserId, ReportCase c, ReportAction action, String reason, Runnable effect) {
		ReportCase.Decision decision = new ReportCase.Decision(action,
				reason == null || reason.isBlank() ? null : reason.trim(), staffUserId, clock.instant());
		ReportCase decided;
		try {
			decided = transactions.writeAgainOnConflict(() -> {
				ReportCase closed = mongo.findAndModify(
						Query.query(Criteria.where("_id").is(c.getId()).and("open").is(true)),
						new Update().unset("open").set("decision", decision),
						FindAndModifyOptions.options().returnNew(true), ReportCase.class);
				if (closed == null) {
					throw new AppException(ErrorCode.REPORT_CASE_DECIDED);
				}
				effect.run();
				events.publishEvent(new ReportEvents.Decided(closed));
				return closed;
			});
		}
		catch (OptimisticLockingFailureException ex) {
			throw new AppException(ErrorCode.CONFLICT, "The item changed meanwhile: try again");
		}
		staff.note("reportCase",
				Map.of("itemType", c.getItemType().name(), "itemId", c.getItemId(), "action", action.name()));
		return decided;
	}

	// ── Erase ────────────────────────────────────────────────────────────────

	/** What people wrote goes twelve months after the decision; who reported, why and what was decided stay. */
	public long erase(Instant now) {
		Instant before = now.atZone(ZoneOffset.UTC).minusMonths(KEPT_MONTHS).toInstant();
		return mongo.updateMulti(Query.query(Criteria.where("decision.at").lt(before).and("erasedAt").is(null)),
				new Update().unset("copies").unset("reports.$[].note").unset("decision.reason").set("erasedAt", now),
				ReportCase.class)
			.getModifiedCount();
	}
}
