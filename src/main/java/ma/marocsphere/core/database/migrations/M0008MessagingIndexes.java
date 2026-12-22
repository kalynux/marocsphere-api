package ma.marocsphere.core.database.migrations;

import java.util.List;
import java.util.Map;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.database.Migration;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.IndexDefinition;
import org.springframework.data.mongodb.core.index.PartialIndexFilter;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.stereotype.Component;

/**
 * Messaging and support (3.7, ADR-001 § 11):
 * <ul>
 *   <li>{@code conversations}: one per client and artisan or guide (unique, partial on
 *       {@code DIRECT}); at most one open support conversation per user (unique, partial on open
 *       {@code SUPPORT}); each side's list by latest activity; the support inbox.</li>
 *   <li>{@code messages}: a conversation's messages in order.</li>
 * </ul>
 */
@Component
public class M0008MessagingIndexes implements Migration {

	@Override
	public String id() {
		return "0008-messaging-indexes";
	}

	@Override
	public String description() {
		return "conversations and messages have no indexes: get-or-create races and the lists scan";
	}

	@Override
	public void apply(Context ctx) {
		Map<String, List<IndexDefinition>> indexes = Map.of(
				Collections.CONVERSATIONS, List.of(
						new Index().on("clientId", Sort.Direction.ASC).on("providerType", Sort.Direction.ASC)
							.on("providerId", Sort.Direction.ASC).unique()
							.partial(PartialIndexFilter.of(Criteria.where("type").is("DIRECT")))
							.named("direct_unique"),
						new Index().on("requesterUserId", Sort.Direction.ASC).unique()
							.partial(PartialIndexFilter.of(Criteria.where("type").is("SUPPORT").and("open").is(true)))
							.named("support_open_unique"),
						new Index().on("clientUserId", Sort.Direction.ASC).on("lastActivityAt", Sort.Direction.DESC)
							.named("client_list"),
						new Index().on("providerUserId", Sort.Direction.ASC).on("lastActivityAt", Sort.Direction.DESC)
							.named("provider_list"),
						new Index().on("type", Sort.Direction.ASC).on("open", Sort.Direction.ASC)
							.on("supportAgentUserId", Sort.Direction.ASC).on("lastActivityAt", Sort.Direction.DESC)
							.named("support_inbox")),
				Collections.MESSAGES, List.of(
						new Index().on("conversationId", Sort.Direction.ASC).on("createdAt", Sort.Direction.ASC)
							.on("_id", Sort.Direction.ASC).named("conversation_time")));
		for (String collection : List.of(Collections.CONVERSATIONS, Collections.MESSAGES)) {
			for (IndexDefinition index : indexes.get(collection)) {
				if (ctx.dryRun()) {
					ctx.log().info("would create {} {} on {}", index.getIndexKeys(), index.getIndexOptions(), collection);
					continue;
				}
				ctx.mongo().indexOps(collection).createIndex(index);
			}
		}
	}
}
