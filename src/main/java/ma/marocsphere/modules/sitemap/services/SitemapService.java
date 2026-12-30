package ma.marocsphere.modules.sitemap.services;

import java.util.List;

import ma.marocsphere.modules.artisans.models.Artisan;
import ma.marocsphere.modules.catalog.models.Product;
import ma.marocsphere.modules.catalog.services.ProductService;
import ma.marocsphere.modules.cooperatives.models.Cooperative;
import ma.marocsphere.modules.cooperatives.services.CooperativePageService;
import ma.marocsphere.modules.experiences.models.Experience;
import ma.marocsphere.modules.experiences.services.ExperienceService;
import ma.marocsphere.modules.guides.models.Guide;
import ma.marocsphere.modules.guides.services.GuideService;
import ma.marocsphere.modules.landmarks.models.Landmark;
import ma.marocsphere.modules.sitemap.dto.SitemapDtos;
import org.bson.types.ObjectId;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.stereotype.Service;

/**
 * The pages search engines should know (launch plan P4.4, D-96). What is on the marketplace is each
 * module's own rule, never written again here. An artisan or a guide with nothing to buy or book is
 * left out: their page exists, but is nearly empty.
 */
@Service
public class SitemapService {

	private final MongoTemplate mongo;

	public SitemapService(MongoTemplate mongo) {
		this.mongo = mongo;
	}

	public Page<SitemapDtos.Entry> pages(SitemapDtos.PageType type, Pageable pageable) {
		return switch (type) {
			case PRODUCT -> entries(Product.class, ProductService.publicCriteria(), pageable);
			case EXPERIENCE -> entries(Experience.class, ExperienceService.publicCriteria(), pageable);
			case ARTISAN -> entries(Artisan.class, withAProduct(), pageable);
			case GUIDE -> entries(Guide.class, withSomethingToBook(), pageable);
			case LANDMARK -> entries(Landmark.class, new Criteria(), pageable);
			case COOPERATIVE -> entries(Cooperative.class, CooperativePageService.publicCriteria(), pageable);
		};
	}

	/** A product on the marketplace says its artisan is there too ({@code artisanEnabled}). */
	private Criteria withAProduct() {
		return Criteria.where("_id").in(owners(Product.class, ProductService.publicCriteria(), "artisanId"));
	}

	private Criteria withSomethingToBook() {
		return GuideService.listedCriteria()
			.orOperator(Criteria.where("privateTour.enabled").is(true),
					Criteria.where("_id").in(owners(Experience.class, ExperienceService.publicCriteria(), "guideId")));
	}

	private List<ObjectId> owners(Class<?> listing, Criteria criteria, String ownerField) {
		return mongo.query(listing).distinct(ownerField).as(ObjectId.class).matching(Query.query(criteria)).all();
	}

	private Page<SitemapDtos.Entry> entries(Class<?> type, Criteria criteria, Pageable pageable) {
		Query query = Query.query(criteria).with(pageable);
		query.fields().include("updatedAt");
		List<SitemapDtos.Entry> content = mongo.query(type).as(SitemapDtos.Entry.class).matching(query).all();
		return PageableExecutionUtils.getPage(content, pageable, () -> mongo.count(Query.query(criteria), type));
	}
}
