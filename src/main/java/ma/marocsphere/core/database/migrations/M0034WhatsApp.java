package ma.marocsphere.core.database.migrations;

import java.time.Duration;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.database.Migration;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.stereotype.Component;

/** The WhatsApp conversations erase themselves (D-217). */
@Component
public class M0034WhatsApp implements Migration {

	@Override
	public String id() {
		return "0034-whatsapp";
	}

	@Override
	public String description() {
		return "nothing erases the WhatsApp conversations once their time is over";
	}

	@Override
	public void apply(Context ctx) {
		Index index = new Index().on("expiresAt", Sort.Direction.ASC).expire(Duration.ZERO).named("over");
		if (ctx.dryRun()) {
			ctx.log().info("would create {} {} on {}", index.getIndexKeys(), index.getIndexOptions(), Collections.WHATSAPP_CHATS);
			return;
		}
		ctx.mongo().indexOps(Collections.WHATSAPP_CHATS).createIndex(index);
	}
}
