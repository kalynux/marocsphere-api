package ma.marocsphere.core.database.migrations;

import java.util.List;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.database.Migration;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.IndexDefinition;
import org.springframework.stereotype.Component;

/**
 * The staff audit log (3.10, D-65), read newest first: everything, one member's actions, or what
 * was done to one account. The entries are kept: no TTL.
 */
@Component
public class M0011StaffAudit implements Migration {

	@Override
	public String id() {
		return "0011-staff-audit";
	}

	@Override
	public String description() {
		return "audit_log has no indexes: the audit pages scan";
	}

	@Override
	public void apply(Context ctx) {
		List<IndexDefinition> indexes = List.of(
				new Index().on("at", Sort.Direction.DESC).on("_id", Sort.Direction.DESC).named("recent"),
				new Index().on("actorUserId", Sort.Direction.ASC).on("at", Sort.Direction.DESC)
					.on("_id", Sort.Direction.DESC).named("actor_recent"),
				new Index().on("targetId", Sort.Direction.ASC).on("at", Sort.Direction.DESC)
					.on("_id", Sort.Direction.DESC).named("target_recent"));
		for (IndexDefinition index : indexes) {
			if (ctx.dryRun()) {
				ctx.log().info("would create {} {} on {}", index.getIndexKeys(), index.getIndexOptions(), Collections.AUDIT_LOG);
				continue;
			}
			ctx.mongo().indexOps(Collections.AUDIT_LOG).createIndex(index);
		}
	}
}
