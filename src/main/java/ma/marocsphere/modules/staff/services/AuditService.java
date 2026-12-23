package ma.marocsphere.modules.staff.services;

import java.time.Instant;
import java.util.List;

import ma.marocsphere.modules.staff.models.AuditEntry;
import ma.marocsphere.modules.staff.repositories.AuditRepository;
import org.bson.types.ObjectId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.stereotype.Service;

/** The audit log (3.10, D-65): written by {@code PermissionInterceptor}, read by AUDIT_VIEW. */
@Service
public class AuditService {

	private static final Logger log = LoggerFactory.getLogger(AuditService.class);

	private final AuditRepository entries;
	private final MongoTemplate mongo;

	public AuditService(AuditRepository entries, MongoTemplate mongo) {
		this.entries = entries;
		this.mongo = mongo;
	}

	/** Never fails the request it records: the change is already made. */
	public void record(AuditEntry entry) {
		try {
			entries.insert(entry);
		}
		catch (RuntimeException ex) {
			log.error("Audit entry not written: {} {} by {} ({})", entry.getMethod(), entry.getRoute(),
					entry.getActorUserId(), ex.toString());
		}
	}

	public record Filter(String actorUserId, String targetId, Instant from, Instant to) {
	}

	/** Newest first. */
	public Page<AuditEntry> page(Filter f, Pageable pageable) {
		Criteria c = new Criteria();
		if (f.actorUserId() != null && ObjectId.isValid(f.actorUserId())) {
			c = c.and("actorUserId").is(new ObjectId(f.actorUserId()));
		}
		else if (f.actorUserId() != null) {
			return Page.empty(pageable);
		}
		if (f.targetId() != null) {
			c = c.and("targetId").is(f.targetId());
		}
		if (f.from() != null || f.to() != null) {
			Criteria at = Criteria.where("at");
			if (f.from() != null) {
				at = at.gte(f.from());
			}
			if (f.to() != null) {
				at = at.lt(f.to());
			}
			c = new Criteria().andOperator(c, at);
		}
		Query count = Query.query(c);
		List<AuditEntry> content = mongo.find(Query.query(c).with(pageable), AuditEntry.class);
		return PageableExecutionUtils.getPage(content, pageable, () -> mongo.count(count, AuditEntry.class));
	}

}
