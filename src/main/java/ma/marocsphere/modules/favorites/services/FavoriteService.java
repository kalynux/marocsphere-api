package ma.marocsphere.modules.favorites.services;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.modules.artisans.services.ArtisanService;
import ma.marocsphere.modules.catalog.models.Product;
import ma.marocsphere.modules.catalog.services.ProductService;
import ma.marocsphere.modules.catalog.services.ProductViewer;
import ma.marocsphere.modules.clients.services.ClientService;
import ma.marocsphere.modules.experiences.models.Experience;
import ma.marocsphere.modules.experiences.services.ExperienceService;
import ma.marocsphere.modules.experiences.services.ExperienceViewer;
import ma.marocsphere.modules.favorites.dto.FavoriteDtos;
import ma.marocsphere.modules.favorites.models.Favorite;
import ma.marocsphere.modules.favorites.models.FavoriteType;
import ma.marocsphere.modules.favorites.repositories.FavoriteRepository;
import ma.marocsphere.modules.guides.services.GuideService;
import ma.marocsphere.modules.users.events.AccountEnabledChanged;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.models.UserStatus;
import ma.marocsphere.modules.users.services.UserService;
import org.bson.types.ObjectId;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

/**
 * A client's favorites (3.6): products, experiences, artisans and guides. Only what is on the
 * marketplace can be added; a favorite stays when its item leaves and is then shown unavailable.
 * At most {@value #MAX_FAVORITES} per client. Adding twice is harmless.
 */
@Service
public class FavoriteService {

	public static final int MAX_FAVORITES = 500;

	private final FavoriteRepository repository;
	private final ClientService clients;
	private final ProductService products;
	private final ProductViewer productViewer;
	private final ExperienceService experiences;
	private final ExperienceViewer experienceViewer;
	private final ArtisanService artisans;
	private final GuideService guides;
	private final UserService users;

	public FavoriteService(FavoriteRepository repository, ClientService clients, ProductService products,
			ProductViewer productViewer, ExperienceService experiences, ExperienceViewer experienceViewer,
			ArtisanService artisans, GuideService guides, UserService users) {
		this.repository = repository;
		this.clients = clients;
		this.products = products;
		this.productViewer = productViewer;
		this.experiences = experiences;
		this.experienceViewer = experienceViewer;
		this.artisans = artisans;
		this.guides = guides;
		this.users = users;
	}

	/** {@code created} false: it was already a favorite. */
	public record Added(FavoriteDtos.FavoriteView favorite, boolean created) {
	}

	public Added add(String userId, FavoriteDtos.AddRequest req) {
		String clientId = clients.requireOwn(userId).getId();
		FavoriteType type = req.itemType();
		String itemId = req.itemId().trim();
		if (!ObjectId.isValid(itemId) || cards(type, List.of(itemId)).isEmpty()) {
			throw new AppException(ErrorCode.NOT_FOUND, "Nothing on the marketplace has this id");
		}
		var existing = repository.findByClientIdAndItemTypeAndItemId(clientId, type, itemId);
		if (existing.isPresent()) {
			return new Added(views(List.of(existing.get())).getFirst(), false);
		}
		if (repository.countByClientId(clientId) >= MAX_FAVORITES) {
			throw new AppException(ErrorCode.FAVORITE_LIMIT_REACHED, "At most " + MAX_FAVORITES + " favorites: remove some first");
		}
		Favorite saved;
		try {
			saved = repository.save(new Favorite(clientId, type, itemId));
		}
		catch (DuplicateKeyException ex) {
			// Added twice at once: the other request won, which is the same result.
			saved = repository.findByClientIdAndItemTypeAndItemId(clientId, type, itemId).orElseThrow();
			return new Added(views(List.of(saved)).getFirst(), false);
		}
		return new Added(views(List.of(saved)).getFirst(), true);
	}

	/** Removing what is not a favorite does nothing. */
	public void remove(String userId, FavoriteType type, String itemId) {
		String clientId = clients.requireOwn(userId).getId();
		if (itemId != null && ObjectId.isValid(itemId)) {
			repository.deleteByClientIdAndItemTypeAndItemId(clientId, type, itemId);
		}
	}

	/** {@code type} null: every kind. */
	public Page<FavoriteDtos.FavoriteView> page(String userId, FavoriteType type, Pageable pageable) {
		String clientId = clients.requireOwn(userId).getId();
		Page<Favorite> page = type == null ? repository.findByClientId(clientId, pageable)
				: repository.findByClientIdAndItemType(clientId, type, pageable);
		List<FavoriteDtos.FavoriteView> views = views(page.getContent());
		return new PageImpl<>(views, pageable, page.getTotalElements());
	}

	/** Every favorite id of this kind: the frontends fill the hearts with it. */
	public List<String> ids(String userId, FavoriteType type) {
		String clientId = clients.requireOwn(userId).getId();
		return repository.findByClientIdAndItemType(clientId, type).stream().map(Favorite::getItemId).toList();
	}

	/** One lookup per kind of item in the list. */
	private List<FavoriteDtos.FavoriteView> views(List<Favorite> list) {
		Map<FavoriteType, Map<String, ?>> byType = new HashMap<>();
		list.stream()
			.collect(Collectors.groupingBy(Favorite::getItemType,
					Collectors.mapping(Favorite::getItemId, Collectors.toList())))
			.forEach((type, ids) -> byType.put(type, cards(type, ids)));
		return list.stream().map(f -> {
			Object card = byType.getOrDefault(f.getItemType(), Map.of()).get(f.getItemId());
			return new FavoriteDtos.FavoriteView(f.getId(), f.getItemType(), f.getItemId(), card != null, card,
					f.getCreatedAt());
		}).toList();
	}

	/** The marketplace cards of these items, by id: those not on the marketplace are left out. */
	private Map<String, ?> cards(FavoriteType type, List<String> ids) {
		return switch (type) {
			case PRODUCT -> {
				List<Product> found = products.publicByIds(ids);
				List<?> cards = productViewer.cards(found);
				yield byId(found.stream().map(Product::getId).toList(), cards);
			}
			case EXPERIENCE -> {
				List<Experience> found = experiences.publicByIds(ids);
				List<?> cards = experienceViewer.cards(found);
				yield byId(found.stream().map(Experience::getId).toList(), cards);
			}
			case ARTISAN -> artisans.publicProfiles(ids);
			case GUIDE -> guides.publicProfiles(ids);
		};
	}

	private static Map<String, Object> byId(List<String> ids, List<?> cards) {
		Map<String, Object> map = new HashMap<>();
		for (int i = 0; i < ids.size(); i++) {
			map.put(ids.get(i), cards.get(i));
		}
		return map;
	}

	/** A closed client's favorites go: no one will read them again. */
	@EventListener
	public void onAccountEnabledChanged(AccountEnabledChanged event) {
		if (!event.enabled() && event.role() == Role.CLIENT
				&& users.findById(event.userId()).map(User::getStatus).orElse(null) == UserStatus.CLOSED) {
			clients.profileId(event.userId()).ifPresent(repository::deleteByClientId);
		}
	}
}
