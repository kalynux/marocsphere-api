package ma.marocsphere.core.database.migrations;

import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.mongodb.client.model.UpdateOptions;
import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.database.Migration;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.stereotype.Component;

/**
 * The community (launch plan P6.1, D-103): its indexes, and the eight interest groups it opens with. Staff then
 * change them: a group already there is left as it is.
 */
@Component
public class M0028Community implements Migration {

	/** What the ids of these groups start with, so that a second run and the test data find them. */
	private static final String GROUP_ID = "636f6d6d756e6974790000";

	private record Texts(String fr, String en, String ar) {

		Document document() {
			return new Document("fr", fr).append("en", en).append("ar", ar);
		}
	}

	private record Group(String slug, Texts name, Texts description) {
	}

	private static final List<Group> GROUPS = List.of(
			new Group("hiking", new Texts("Randonnée et nature", "Hiking and nature", "المشي في الطبيعة"),
					new Texts("L'Atlas, le Rif, les gorges et les oasis : itinéraires, conseils et photos de marche.",
							"The Atlas, the Rif, gorges and oases: routes, advice and photos from the trail.",
							"الأطلس والريف والمضايق والواحات: مسارات ونصائح وصور من الطريق.")),
			new Group("food", new Texts("Cuisine et saveurs", "Food and flavours", "المطبخ والنكهات"),
					new Texts("Bonnes tables, plats de rue, marchés et recettes ramenées de voyage.",
							"Good tables, street food, markets and recipes brought home.",
							"موائد طيبة وأكلات الشارع وأسواق ووصفات من الرحلة.")),
			new Group("crafts", new Texts("Artisanat", "Crafts", "الصناعة التقليدية"),
					new Texts("Zellige, tapis, cuir, poterie : les ateliers visités et ce qu'on y apprend.",
							"Zellige, rugs, leather, pottery: the workshops you visited and what you learnt there.",
							"الزليج والزرابي والجلد والفخار: الورشات التي زرتموها وما تعلمتموه فيها.")),
			new Group("photography", new Texts("Photographie", "Photography", "التصوير"),
					new Texts("Vos plus belles lumières du Maroc, et les endroits où les trouver.",
							"Your best light in Morocco, and where to find it.",
							"أجمل أضواء المغرب بعدساتكم، وأين تجدونها.")),
			new Group("solo-travel", new Texts("Voyager en solo", "Solo travel", "السفر بمفردك"),
					new Texts("Voyager seul ou seule : étapes, bonnes adresses et conseils pratiques.",
							"Travelling on your own: stops, good addresses and practical advice.",
							"السفر بمفردك: محطات وعناوين جيدة ونصائح عملية.")),
			new Group("family", new Texts("En famille", "Family trips", "السفر مع العائلة"),
					new Texts("Voyager avec des enfants : rythme, activités et lieux qui leur plaisent.",
							"Travelling with children: pace, activities and places they enjoy.",
							"السفر مع الأطفال: الإيقاع والأنشطة والأماكن التي يحبونها.")),
			new Group("history-culture", new Texts("Histoire et culture", "History and culture", "التاريخ والثقافة"),
					new Texts("Médinas, kasbahs, musées, musique et fêtes : comprendre ce que l'on visite.",
							"Medinas, kasbahs, museums, music and festivals: understanding what you visit.",
							"المدن العتيقة والقصبات والمتاحف والموسيقى والمواسم: فهم ما نزوره.")),
			new Group("desert-coast", new Texts("Désert et océan", "Desert and coast", "الصحراء والساحل"),
					new Texts("Dunes, bivouacs, plages et surf, de Merzouga à Dakhla.",
							"Dunes, desert camps, beaches and surf, from Merzouga to Dakhla.",
							"الكثبان والمخيمات والشواطئ وركوب الأمواج، من مرزوكة إلى الداخلة.")));

	/** The id of the group {@code n}, from 1, in the order above. */
	public static ObjectId groupId(int n) {
		return new ObjectId(GROUP_ID + String.format("%02x", n));
	}

	@Override
	public String id() {
		return "0028-community";
	}

	@Override
	public String description() {
		return "the community has no indexes (one like per person needs a unique one) and no interest group";
	}

	@Override
	public void apply(Context ctx) {
		Map<String, List<Index>> indexes = new LinkedHashMap<>();
		indexes.put(Collections.POSTS, List.of(
				new Index().on("status", Sort.Direction.ASC).on("publishedAt", Sort.Direction.DESC)
					.on("_id", Sort.Direction.DESC).named("feed"),
				new Index().on("groupId", Sort.Direction.ASC).on("publishedAt", Sort.Direction.DESC)
					.on("_id", Sort.Direction.DESC).named("group_feed"),
				new Index().on("tags.itemId", Sort.Direction.ASC).on("publishedAt", Sort.Direction.DESC)
					.on("_id", Sort.Direction.DESC).named("tagged"),
				new Index().on("authorUserId", Sort.Direction.ASC).on("createdAt", Sort.Direction.DESC)
					.on("_id", Sort.Direction.DESC).named("author"),
				new Index().on("status", Sort.Direction.ASC).on("updatedAt", Sort.Direction.ASC).named("job_drafts")));
		indexes.put(Collections.POST_LIKES, List.of(
				new Index().on("postId", Sort.Direction.ASC).on("userId", Sort.Direction.ASC).unique()
					.named("post_user_unique"),
				new Index().on("userId", Sort.Direction.ASC).named("user")));
		indexes.put(Collections.INTEREST_GROUPS, List.of(
				new Index().on("slug", Sort.Direction.ASC).unique().named("slug_unique")));
		indexes.put(Collections.GROUP_MEMBERS, List.of(
				new Index().on("groupId", Sort.Direction.ASC).on("userId", Sort.Direction.ASC).unique()
					.named("group_user_unique"),
				new Index().on("userId", Sort.Direction.ASC).named("user")));
		indexes.put(Collections.USER_BLOCKS, List.of(
				new Index().on("blockerUserId", Sort.Direction.ASC).on("blockedUserId", Sort.Direction.ASC).unique()
					.named("pair_unique"),
				new Index().on("blockedUserId", Sort.Direction.ASC).named("blocked")));
		indexes.forEach((collection, list) -> list.forEach(index -> {
			if (ctx.dryRun()) {
				ctx.log().info("would create {} {} on {}", index.getIndexKeys(), index.getIndexOptions(), collection);
				return;
			}
			ctx.mongo().indexOps(collection).createIndex(index);
		}));

		Date now = new Date();
		for (int n = 1; n <= GROUPS.size(); n++) {
			Group g = GROUPS.get(n - 1);
			if (ctx.mongo().getCollection(Collections.INTEREST_GROUPS).countDocuments(new Document("slug", g.slug())) > 0) {
				continue;
			}
			if (ctx.dryRun()) {
				ctx.log().info("would create the interest group {}", g.slug());
				continue;
			}
			ctx.mongo().getCollection(Collections.INTEREST_GROUPS)
				.updateOne(new Document("_id", groupId(n)),
						new Document("$setOnInsert", new Document("slug", g.slug()).append("name", g.name().document())
							.append("description", g.description().document())
							.append("position", n * 10)
							.append("createdAt", now)
							.append("updatedAt", now)),
						new UpdateOptions().upsert(true));
		}
	}
}
