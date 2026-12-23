package ma.marocsphere.core.database.migrations;

import java.util.List;
import java.util.Map;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.database.Migration;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.IndexDefinition;
import org.springframework.stereotype.Component;

/**
 * The AI assistant (3.9, D-63):
 * <ul>
 *   <li>{@code assistant_conversations}: a client's list, most recently active first.</li>
 *   <li>{@code assistant_messages}: a conversation's messages in order; a client's messages, all
 *       deleted when the account closes.</li>
 * </ul>
 */
@Component
public class M0010AssistantIndexes implements Migration {

	@Override
	public String id() {
		return "0010-assistant-indexes";
	}

	@Override
	public String description() {
		return "assistant conversations and messages have no indexes: the lists and the history scan";
	}

	@Override
	public void apply(Context ctx) {
		Map<String, List<IndexDefinition>> indexes = Map.of(
				Collections.ASSISTANT_CONVERSATIONS, List.of(
						new Index().on("clientId", Sort.Direction.ASC).on("lastActivityAt", Sort.Direction.DESC)
							.on("_id", Sort.Direction.DESC).named("client_recent")),
				Collections.ASSISTANT_MESSAGES, List.of(
						new Index().on("conversationId", Sort.Direction.ASC).on("createdAt", Sort.Direction.ASC)
							.on("_id", Sort.Direction.ASC).named("conversation_time"),
						new Index().on("clientId", Sort.Direction.ASC).named("client")));
		for (String collection : List.of(Collections.ASSISTANT_CONVERSATIONS, Collections.ASSISTANT_MESSAGES)) {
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
