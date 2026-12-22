package ma.marocsphere.core.database.migrations;

import java.util.List;

import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Updates;
import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.database.Migration;
import ma.marocsphere.core.text.NameKey;
import ma.marocsphere.modules.landmarks.models.PriceCategory;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.index.GeoSpatialIndexType;
import org.springframework.data.mongodb.core.index.GeospatialIndex;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.IndexDefinition;
import org.springframework.data.mongodb.core.index.TextIndexDefinition;
import org.springframework.stereotype.Component;

/**
 * Landmarks and itineraries (3.8):
 * <ol>
 *   <li>Landmarks written before 3.8 (the dev seed) get what the module now keeps: {@code nameKey}
 *       and {@code zoneKey} (the unique name-in-zone, the zone filter), {@code version: 0} (Spring
 *       Data would insert a document with none again) and {@code priceCategory} worked out from the
 *       fee (D-61). Only those missing a key or the version, so a re-run changes nothing.</li>
 *   <li>Indexes:
 *     <ul>
 *       <li>{@code landmarks}: one per name and zone (unique; the CSV import updates by it, D-60);
 *           the map's {@code near} filter (2dsphere); the zone and category filters; a text index
 *           on {@code name} (weight 3) and {@code description}, language {@code none}.</li>
 *       <li>{@code itineraries}: the client's list, most recently changed first.</li>
 *     </ul>
 *   </li>
 * </ol>
 */
@Component
public class M0009LandmarksItineraries implements Migration {

	@Override
	public String id() {
		return "0009-landmarks-itineraries";
	}

	@Override
	public String description() {
		return "landmarks lack their name and zone keys and a version; landmarks and itineraries have no indexes";
	}

	@Override
	public void apply(Context ctx) {
		MongoCollection<Document> landmarks = ctx.mongo().getCollection(Collections.LANDMARKS);
		Bson stale = Filters.or(Filters.exists("nameKey", false), Filters.exists("version", false));
		if (ctx.dryRun()) {
			ctx.log().info("would add keys and a version to {} landmarks", landmarks.countDocuments(stale));
		}
		else {
			for (Document l : landmarks.find(stale)) {
				Number fee = l.get("entryFee", Number.class);
				landmarks.updateOne(Filters.eq("_id", l.get("_id")), Updates.combine(
						Updates.set("nameKey", NameKey.of(l.getString("name"))),
						Updates.set("zoneKey", NameKey.of(l.getString("zone"))),
						Updates.set("priceCategory", PriceCategory.of(fee == null ? 0 : fee.longValue()).name()),
						l.containsKey("version") ? Updates.set("version", l.get("version")) : Updates.set("version", 0L)));
			}
		}

		create(ctx, Collections.LANDMARKS, List.of(
				new Index().on("nameKey", Sort.Direction.ASC).on("zoneKey", Sort.Direction.ASC).unique()
					.named("name_zone_unique"),
				new GeospatialIndex("location").typed(GeoSpatialIndexType.GEO_2DSPHERE).named("location_2dsphere"),
				new Index().on("zoneKey", Sort.Direction.ASC).on("category", Sort.Direction.ASC)
					.on("nameKey", Sort.Direction.ASC).named("zone_category"),
				new Index().on("category", Sort.Direction.ASC).on("nameKey", Sort.Direction.ASC).named("category"),
				TextIndexDefinition.builder()
					.named("text_name_description")
					.withDefaultLanguage("none")
					.onField("name", 3F)
					.onField("description")
					.build()));
		create(ctx, Collections.ITINERARIES, List.of(
				new Index().on("clientId", Sort.Direction.ASC).on("updatedAt", Sort.Direction.DESC)
					.named("client_recent")));
	}

	private static void create(Context ctx, String collection, List<IndexDefinition> indexes) {
		for (IndexDefinition index : indexes) {
			if (ctx.dryRun()) {
				ctx.log().info("would create {} {} on {}", index.getIndexKeys(), index.getIndexOptions(), collection);
				continue;
			}
			ctx.mongo().indexOps(collection).createIndex(index);
		}
	}
}
