package ma.marocsphere.modules.reports.services;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import ma.marocsphere.core.auth.Permission;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.modules.artisans.models.Artisan;
import ma.marocsphere.modules.artisans.services.ArtisanService;
import ma.marocsphere.modules.bookings.models.ProviderType;
import ma.marocsphere.modules.catalog.models.Product;
import ma.marocsphere.modules.catalog.services.ProductService;
import ma.marocsphere.modules.community.models.Post;
import ma.marocsphere.modules.community.services.PostService;
import ma.marocsphere.modules.experiences.models.Experience;
import ma.marocsphere.modules.experiences.services.ExperienceService;
import ma.marocsphere.modules.guides.models.Guide;
import ma.marocsphere.modules.guides.services.GuideService;
import ma.marocsphere.modules.messaging.models.Message;
import ma.marocsphere.modules.messaging.services.DirectConversationService;
import ma.marocsphere.modules.reports.dto.ReportDtos.ItemState;
import ma.marocsphere.modules.reports.models.ReportCase;
import ma.marocsphere.modules.reports.models.ReportItemType;
import ma.marocsphere.modules.reviews.models.Review;
import ma.marocsphere.modules.reviews.services.ReviewService;
import ma.marocsphere.modules.trips.models.TripGroup;
import ma.marocsphere.modules.trips.models.TripMessage;
import ma.marocsphere.modules.trips.services.TripDiscussionService;
import ma.marocsphere.modules.trips.services.TripService;
import org.springframework.stereotype.Component;

/** The items a report can be about, read and hidden through the modules that own them (P3.4). */
@Component
public class ReportedItems {

	/** An item as the person who reports it sees it now. */
	record Item(String id, String ownerUserId, String conversationId, ReportCase.Copy copy) {
	}

	private final ProductService products;
	private final ExperienceService experiences;
	private final ArtisanService artisans;
	private final GuideService guides;
	private final ReviewService reviews;
	private final DirectConversationService conversations;
	private final PostService posts;
	private final TripService trips;
	private final TripDiscussionService discussions;

	public ReportedItems(ProductService products, ExperienceService experiences, ArtisanService artisans,
			GuideService guides, ReviewService reviews, DirectConversationService conversations, PostService posts,
			TripService trips, TripDiscussionService discussions) {
		this.products = products;
		this.experiences = experiences;
		this.artisans = artisans;
		this.guides = guides;
		this.reviews = reviews;
		this.conversations = conversations;
		this.posts = posts;
		this.trips = trips;
		this.discussions = discussions;
	}

	/** @throws AppException NOT_FOUND when this person cannot see it: a report never tells that it exists */
	Item visibleTo(String userId, ReportItemType type, String id) {
		return switch (type) {
			case PRODUCT -> {
				Product p = products.require(id);
				if (!p.isPublic()) {
					throw notFound();
				}
				yield new Item(p.getId(), artisans.require(p.getArtisanId()).getUserId(), null,
						copy(p.getName(), null, p.getDescription(), list(p.getMaterials()), p.getManufacturingProcess(),
								p.getWorkshop() == null ? null : p.getWorkshop().description()));
			}
			case EXPERIENCE -> {
				Experience e = experiences.require(id);
				if (!e.isPublic()) {
					throw notFound();
				}
				yield new Item(e.getId(), guides.require(e.getGuideId()).getUserId(), null,
						copy(e.getTitle(), null, e.getDescription(), e.getProgram(), e.getMeetingPoint(),
								list(e.getIncluded()), list(e.getNotIncluded())));
			}
			case ARTISAN -> {
				Artisan a = artisans.require(id);
				if (!a.isAccountEnabled()) {
					throw notFound();
				}
				yield new Item(a.getId(), a.getUserId(), null, copy(null, null, a.getBio()));
			}
			case GUIDE -> {
				Guide g = guides.requireListed(id);
				yield new Item(g.getId(), g.getUserId(), null, copy(null, null, g.getBio(), list(g.getSpecialties())));
			}
			case REVIEW -> {
				Review r = reviews.require(id);
				boolean aboutThem = userId.equals(r.getTargetUserId());
				if (r.isHidden() || (!aboutThem && !isOnAPage(r))) {
					throw notFound();
				}
				yield new Item(r.getId(), r.getClientUserId(), null, copy(null, r.getRating(), r.getComment()));
			}
			case MESSAGE -> {
				Message m = conversations.messageOf(userId, id);
				yield new Item(m.getId(), m.getSenderUserId(), m.getConversationId(), copy(null, null, m.getBody()));
			}
			case POST -> {
				Post p = posts.requireVisible(null, id);
				yield new Item(p.getId(), p.getAuthorUserId(), null, copy(null, null, p.getText()));
			}
			case TRIP -> {
				TripGroup t = trips.requireVisible(userId, id);
				yield new Item(t.getId(), t.getOrganiserUserId(), null, copy(t.getTitle(), null, t.getDescription()));
			}
			case TRIP_MESSAGE -> {
				TripMessage m = discussions.messageOf(userId, id);
				yield new Item(m.getId(), m.getSenderUserId(), null, copy(null, null, m.getBody()));
			}
		};
	}

	/** Null for a message: it is always where it was. */
	ItemState stateOf(ReportCase c) {
		String id = c.getItemId();
		return switch (c.getItemType()) {
			case PRODUCT -> {
				Product p = products.require(id);
				yield state(p.getDeletedAt() != null, p.isHidden(), p.isPublic());
			}
			case EXPERIENCE -> {
				Experience e = experiences.require(id);
				yield state(e.getDeletedAt() != null, e.isHidden(), e.isPublic());
			}
			case ARTISAN -> state(false, false, artisans.require(id).isAccountEnabled());
			case GUIDE -> state(false, false, guides.require(id).isListed());
			case REVIEW -> {
				Optional<Review> r = reviews.find(id);
				yield state(r.isEmpty(), r.map(Review::isHidden).orElse(false), r.map(this::isOnAPage).orElse(false));
			}
			case MESSAGE -> null;
			case POST -> {
				Optional<Post> p = posts.find(id);
				yield state(p.isEmpty(), p.map(Post::isHidden).orElse(false), p.map(Post::isPublic).orElse(false));
			}
			case TRIP -> {
				Optional<TripGroup> t = trips.find(id);
				yield state(t.isEmpty(), t.map(TripGroup::isHidden).orElse(false), t.map(trips::isListed).orElse(false));
			}
			case TRIP_MESSAGE -> {
				Optional<TripMessage> m = discussions.find(id);
				yield state(m.isEmpty(), m.map(TripMessage::isHidden).orElse(false), true);
			}
		};
	}

	/** The one hiding such an item needs everywhere. @throws AppException REPORT_NOT_HIDEABLE */
	static Permission permissionToHide(ReportItemType type) {
		return switch (type) {
			case PRODUCT, EXPERIENCE -> Permission.CATALOG_MODERATE;
			case REVIEW -> Permission.REVIEWS_MODERATE;
			case POST, TRIP, TRIP_MESSAGE -> Permission.COMMUNITY_MODERATE;
			case ARTISAN, GUIDE, MESSAGE -> throw new AppException(ErrorCode.REPORT_NOT_HIDEABLE);
		};
	}

	/** What its owner deleted meanwhile is gone already: nothing to hide. */
	void hide(ReportCase c, String staffUserId, String reason) {
		if (stateOf(c) == ItemState.DELETED) {
			return;
		}
		switch (c.getItemType()) {
			case PRODUCT -> products.hide(staffUserId, c.getItemId(), reason);
			case EXPERIENCE -> experiences.hide(staffUserId, c.getItemId(), reason);
			case REVIEW -> reviews.hide(staffUserId, c.getItemId(), reason);
			case POST -> posts.hide(staffUserId, c.getItemId(), reason);
			case TRIP -> trips.hide(staffUserId, c.getItemId(), reason);
			case TRIP_MESSAGE -> discussions.hide(staffUserId, c.getItemId(), reason);
			case ARTISAN, GUIDE, MESSAGE -> throw new AppException(ErrorCode.REPORT_NOT_HIDEABLE);
		}
	}

	/** One more person reported it: enough of them hide a post until staff decide. */
	void reported(ReportCase c) {
		if (c.getItemType() == ReportItemType.POST) {
			posts.reported(c.getItemId(), c.getReports().stream().map(ReportCase.Report::reporterUserId).toList());
		}
	}

	/** Staff found no problem: a post its reports had hidden is shown again. */
	void dismissed(ReportCase c) {
		if (c.getItemType() == ReportItemType.POST) {
			posts.reportsDismissed(c.getItemId());
		}
	}

	/** Visitors read a review on the page of its artisan or guide, while there is one. */
	private boolean isOnAPage(Review r) {
		return r.getTargetType() == ProviderType.ARTISAN ? artisans.require(r.getTargetId()).isAccountEnabled()
				: guides.require(r.getTargetId()).isListed();
	}

	private static ItemState state(boolean deleted, boolean hidden, boolean onSite) {
		if (deleted) {
			return ItemState.DELETED;
		}
		if (hidden) {
			return ItemState.HIDDEN;
		}
		return onSite ? ItemState.ON_SITE : ItemState.OFF_SITE;
	}

	private static String list(List<String> values) {
		return values == null ? null : String.join(", ", values);
	}

	private static ReportCase.Copy copy(String title, Integer rating, String... texts) {
		String text = Stream.of(texts).filter(t -> t != null && !t.isBlank()).collect(Collectors.joining("\n\n"));
		return new ReportCase.Copy(title, text.isEmpty() ? null : text, rating);
	}

	private static AppException notFound() {
		return new AppException(ErrorCode.NOT_FOUND, "Nothing you can report has this id");
	}
}
