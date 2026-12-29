package ma.marocsphere.core.database.migrations;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Updates;
import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.database.Migration;
import ma.marocsphere.core.text.NameKey;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.springframework.stereotype.Component;

/**
 * An artisan's craft becomes a code (launch plan P4.3, D-92):
 *
 * <ol>
 *   <li>{@code craftCategory}: the known words, in French or English, whatever their case and accents,
 *       become their code; any other text becomes {@code OTHER}. A missing craft stays missing.</li>
 *   <li>{@code craftKey} (D-88) is removed: the filter compares the code.</li>
 * </ol>
 *
 * The API cannot read a craft that is not a code, so this runs before the new version starts.
 */
@Component
public class M0025CraftCodes implements Migration {

	private static final String OTHER = "OTHER";

	/** Code by {@link NameKey}. The codes are written here, not read from the enum: a migration does not change. */
	private static final Map<String, String> CODES = new HashMap<>();

	static {
		known("CARPETS", "tapis", "carpet", "rug", "rugs", "carpets and rugs", "kilim", "kilims");
		known("WEAVING", "tissage", "tisserand", "tisserande", "weaver", "textile", "textiles");
		known("EMBROIDERY", "broderie", "broderies", "brodeur", "brodeuse", "embroiderer");
		known("POTTERY", "poterie", "potier", "potière", "potter", "céramique", "céramiques", "céramiste", "ceramic", "ceramics",
				"poterie et céramique", "pottery and ceramics");
		known("ZELLIGE", "zelliges", "zellij", "mosaïque", "mosaic");
		known("LEATHERWORK", "maroquinerie", "maroquinier", "maroquinière", "cuir", "travail du cuir", "tannerie", "tanneur",
				"leather");
		known("JEWELRY", "bijouterie", "bijoutier", "bijoutière", "bijoux", "joaillerie", "joaillier", "jewellery", "jeweler",
				"jeweller");
		known("WOODWORK", "menuiserie", "menuisier", "ébénisterie", "ébéniste", "marqueterie", "bois", "travail du bois", "wood",
				"woodworking", "carpentry", "carpenter");
		known("METALWORK", "dinanderie", "dinandier", "ferronnerie", "ferronnier", "dinanderie et ferronnerie", "fer forgé",
				"métal", "metal", "travail du métal");
		known("BASKETRY", "vannerie", "vannier", "vannière", "baskets");
		known("MUSICAL_INSTRUMENTS", "instruments de musique", "lutherie", "luthier");
		known("COSMETICS", "cosmétique", "cosmétiques", "cosmétiques naturels", "natural cosmetics", "huile d'argan", "argan",
				"argan oil", "savon", "soap");
		known("FOOD", "produits du terroir", "alimentation", "épices", "spices");
		known(OTHER, "autre", "autres");
	}

	private static void known(String code, String... words) {
		CODES.put(NameKey.of(code), code);
		for (String word : words) {
			CODES.put(NameKey.of(word), code);
		}
	}

	@Override
	public String id() {
		return "0025-craft-codes";
	}

	@Override
	public String description() {
		return "the API cannot read an artisan whose craft is still a typed word";
	}

	@Override
	public void apply(Context ctx) {
		MongoCollection<Document> artisans = ctx.mongo().getCollection(Collections.ARTISANS);
		List<String> typed = artisans.distinct("craftCategory", Filters.type("craftCategory", "string"), String.class)
			.into(new ArrayList<>());
		for (String craft : typed) {
			String code = CODES.getOrDefault(NameKey.of(craft), OTHER);
			if (code.equals(craft)) {
				continue;
			}
			Bson same = Filters.eq("craftCategory", craft);
			if (ctx.dryRun()) {
				ctx.log().info("would turn the craft \"{}\" into {} on {} artisans", craft, code, artisans.countDocuments(same));
				continue;
			}
			long changed = artisans.updateMany(same, Updates.set("craftCategory", code)).getModifiedCount();
			ctx.log().info("the craft \"{}\" is now {} on {} artisans", craft, code, changed);
		}

		Bson keyed = Filters.exists("craftKey");
		if (ctx.dryRun()) {
			ctx.log().info("would remove craftKey from {} artisans", artisans.countDocuments(keyed));
			return;
		}
		artisans.updateMany(keyed, Updates.unset("craftKey"));
	}
}
