package ma.marocsphere.modules.catalog.services;

import java.time.Instant;
import java.util.List;

import ma.marocsphere.core.common.PublicationStatus;
import ma.marocsphere.modules.artisans.models.Artisan;
import ma.marocsphere.modules.artisans.services.ArtisanService;
import ma.marocsphere.modules.catalog.dto.ProductViews;
import ma.marocsphere.modules.catalog.dto.SustainabilityRequest;
import ma.marocsphere.modules.catalog.models.Product;
import ma.marocsphere.modules.catalog.sustainability.Sustainability;
import ma.marocsphere.modules.catalog.sustainability.SustainabilityEngine;
import ma.marocsphere.modules.catalog.sustainability.SustainabilitySummary;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

/**
 * Products' sustainability assessments, and the artisan totals computed from them when read
 * (D-52). The artisan's dashboard counts every product that is not deleted, drafts included, as
 * legacy did; the public totals count the published ones only, the products a visitor can see.
 */
@Service
public class SustainabilityService {

	private final ProductService products;
	private final ArtisanService artisans;
	private final MongoTemplate mongo;

	public SustainabilityService(ProductService products, ArtisanService artisans, MongoTemplate mongo) {
		this.products = products;
		this.artisans = artisans;
		this.mongo = mongo;
	}

	/** Creates or replaces the assessment, and computes the score, the badge and the estimates. */
	public Sustainability assess(String userId, String productId, SustainabilityRequest req) {
		Product product = products.requireOwn(userId, productId);
		Sustainability.Materials m = req.materialsModel();
		Sustainability.Production p = req.productionModel();
		Sustainability.Logistics l = req.logisticsModel();
		Sustainability assessed = new Sustainability(m, p, l,
				SustainabilityEngine.compute(m, p, l, product.getCategory(), Instant.now()));
		product.setSustainability(assessed);
		return products.save(product).getSustainability();
	}

	public SustainabilitySummary publicSummary(String artisanId) {
		return SustainabilitySummary.of(assessments(liveOf(products.requirePublicArtisan(artisanId).getId())
			.and("status").is(PublicationStatus.PUBLISHED)));
	}

	public ProductViews.SustainabilityDashboard dashboard(String userId) {
		Artisan artisan = artisans.requireOwn(userId);
		List<Sustainability> all = assessments(liveOf(artisan.getId()));
		long total = mongo.count(Query.query(liveOf(artisan.getId())), Product.class);
		return new ProductViews.SustainabilityDashboard((int) total, SustainabilitySummary.of(all),
				SustainabilitySummary.badgeCounts(all));
	}

	private List<Sustainability> assessments(Criteria which) {
		Query query = Query.query(which.and("sustainability").ne(null));
		query.fields().include("sustainability");
		return mongo.find(query, Product.class).stream().map(Product::getSustainability).toList();
	}

	private static Criteria liveOf(String artisanId) {
		return Criteria.where("artisanId").is(artisanId).and("deletedAt").is(null);
	}
}
