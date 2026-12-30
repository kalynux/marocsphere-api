package ma.marocsphere.modules.passports.services;

import java.util.List;
import java.util.Map;
import java.util.Objects;

import ma.marocsphere.core.images.ImageGallery;
import ma.marocsphere.modules.artisans.models.Artisan;
import ma.marocsphere.modules.artisans.services.ArtisanService;
import ma.marocsphere.modules.catalog.models.Product;
import ma.marocsphere.modules.catalog.services.ProductService;
import ma.marocsphere.modules.cooperatives.models.Cooperative;
import ma.marocsphere.modules.cooperatives.services.CooperativeService;
import ma.marocsphere.modules.passports.dto.PassportDtos;
import ma.marocsphere.modules.passports.dto.PassportDtos.Link;
import ma.marocsphere.modules.passports.models.Passport;
import ma.marocsphere.modules.reviews.services.ReviewViewer;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.services.UserService;
import org.springframework.stereotype.Component;

/** Turns passports into answers, with the pages they lead to as they are now. */
@Component
public class PassportViewer {

	private final ProductService products;
	private final ArtisanService artisans;
	private final CooperativeService cooperatives;
	private final UserService users;
	private final ImageGallery gallery;

	public PassportViewer(ProductService products, ArtisanService artisans, CooperativeService cooperatives, UserService users,
			ImageGallery gallery) {
		this.products = products;
		this.artisans = artisans;
		this.cooperatives = cooperatives;
		this.users = users;
		this.gallery = gallery;
	}

	/** No name but the one the artisan agreed to, in the facts: the artisan's link carries none. */
	public PassportDtos.PublicPassport view(Passport p) {
		Product product = products.require(p.getProductId());
		Links links = links(List.of(p));
		Link artisan = links.artisan(p);
		return new PassportDtos.PublicPassport(p.getNumber(), p.getName(), p.isUniquePiece(),
				gallery.coverUrl(product.getImages()), gallery.coverSizes(product.getImages()),
				p.getFacts().stream()
					.map(f -> new PassportDtos.Fact(f.kind(), f.value(), f.declaredOn(), f.verifiedOn()))
					.toList(),
				p.getWords(), artisan == null ? null : new Link(artisan.id(), null, artisan.onSite()), links.cooperative(p),
				link(product), p.getUpdatedAt());
	}

	public List<PassportDtos.StaffPassport> staff(List<Passport> list) {
		Links links = links(list);
		return list.stream()
			.map(p -> new PassportDtos.StaffPassport(p.getId(), p.getNumber(), p.getName(), p.isUniquePiece(), p.getFacts(),
					p.getWords(), p.getNameAgreedOn(), links.artisan(p), links.cooperative(p),
					link(products.require(p.getProductId())), p.isComplete(), p.getPublishedAt(), p.getCreatedAt(),
					p.getUpdatedAt()))
			.toList();
	}

	public PassportDtos.StaffPassport staff(Passport p) {
		return staff(List.of(p)).getFirst();
	}

	private static Link link(Product product) {
		return new Link(product.getId(), product.getName(), product.isPublic());
	}

	private Links links(List<Passport> list) {
		Map<String, Artisan> byId = artisans.findByIds(list.stream().map(Passport::getArtisanId).toList());
		return new Links(byId, users.findByIds(byId.values().stream().map(Artisan::getUserId).toList()),
				cooperatives.findByIds(byId.values().stream().map(Artisan::getCooperativeId).filter(Objects::nonNull).toList()));
	}

	private record Links(Map<String, Artisan> artisans, Map<String, User> people, Map<String, Cooperative> cooperatives) {

		Link artisan(Passport p) {
			Artisan a = artisans.get(p.getArtisanId());
			return a == null ? null
					: new Link(a.getId(), ReviewViewer.fullName(people.get(a.getUserId())), a.isAccountEnabled());
		}

		Link cooperative(Passport p) {
			Artisan a = artisans.get(p.getArtisanId());
			Cooperative c = a == null || a.getCooperativeId() == null ? null : cooperatives.get(a.getCooperativeId());
			return c == null ? null : new Link(c.getId(), c.getName(), c.isPublished());
		}
	}
}
