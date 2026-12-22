package ma.marocsphere.modules.bookings.services;

import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.modules.artisans.services.ArtisanService;
import ma.marocsphere.modules.bookings.models.OfferingType;
import ma.marocsphere.modules.bookings.models.ProviderType;
import ma.marocsphere.modules.bookings.models.Reservation;
import ma.marocsphere.modules.catalog.models.Product;
import ma.marocsphere.modules.catalog.models.WorkshopOption;
import ma.marocsphere.modules.catalog.services.ProductService;
import ma.marocsphere.modules.experiences.models.Experience;
import ma.marocsphere.modules.experiences.services.ExperienceService;
import ma.marocsphere.modules.guides.models.Guide;
import ma.marocsphere.modules.guides.models.PrivateTour;
import ma.marocsphere.modules.guides.services.GuideService;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.services.UserService;
import org.springframework.stereotype.Component;

/**
 * Reads a workshop, an experience or a private tour into an {@link Offering}, through the module
 * that owns it: bookings never read those collections themselves.
 *
 * <p>{@link #bookable} is for clients: off the marketplace answers 404, as everywhere else; on it
 * but switched off or without a price answers {@code BOOKING_NOT_BOOKABLE}. The {@code own…}
 * methods are for the provider editing their availability, bookable or not.
 */
@Component
public class OfferingResolver {

	/** A workshop with no notice of its own (ADR-002 D-2). */
	static final int DEFAULT_NOTICE_HOURS = 24;

	private final ProductService products;
	private final ArtisanService artisans;
	private final ExperienceService experiences;
	private final GuideService guides;
	private final UserService users;

	public OfferingResolver(ProductService products, ArtisanService artisans, ExperienceService experiences,
			GuideService guides, UserService users) {
		this.products = products;
		this.artisans = artisans;
		this.experiences = experiences;
		this.guides = guides;
		this.users = users;
	}

	/** What a client may book now. */
	public Offering bookable(OfferingType type, String id) {
		return switch (type) {
			case WORKSHOP -> {
				Product product = products.publicProduct(id);
				WorkshopOption w = product.getWorkshop();
				if (!product.isWorkshopEnabled() || w.pricePerPerson() == null || w.durationMinutes() == null
						|| w.maxParticipants() == null) {
					throw notBookable("This product has no workshop to book");
				}
				yield workshop(product);
			}
			case EXPERIENCE -> experience(experiences.publicExperience(id));
			case GUIDE -> {
				Guide guide = guides.requireListed(id);
				PrivateTour tour = guide.getPrivateTour();
				if (tour == null || !tour.enabled() || tour.pricePerHour() == null) {
					throw notBookable("This guide does not offer private tours at the moment");
				}
				yield privateTour(guide);
			}
		};
	}

	public Offering ownWorkshop(String userId, String productId) {
		return workshop(products.requireOwn(userId, productId));
	}

	public Offering ownExperience(String userId, String experienceId) {
		return experience(experiences.requireOwn(userId, experienceId));
	}

	public Offering ownPrivateTour(String userId) {
		return privateTour(guides.requireOwn(userId));
	}

	private Offering workshop(Product p) {
		WorkshopOption w = p.getWorkshop();
		String providerUserId = artisans.require(p.getArtisanId()).getUserId();
		if (w == null) {
			return new Offering(OfferingType.WORKSHOP, p.getId(), ProviderType.ARTISAN, p.getArtisanId(), providerUserId,
					p.getName(), null, null, "MAD", Reservation.PriceUnit.PERSON, null, 0, null, null,
					DEFAULT_NOTICE_HOURS, null, null);
		}
		return new Offering(OfferingType.WORKSHOP, p.getId(), ProviderType.ARTISAN, p.getArtisanId(), providerUserId,
				p.getName(), w.meetingAddress() == null ? null : w.meetingAddress().city(), w.pricePerPerson(),
				w.currency() == null ? "MAD" : w.currency(), Reservation.PriceUnit.PERSON, w.durationMinutes(),
				w.maxParticipants() == null ? 0 : w.maxParticipants(), null, null,
				w.minNoticeHours() == null ? DEFAULT_NOTICE_HOURS : w.minNoticeHours(), null, w.meetingAddress());
	}

	private Offering experience(Experience e) {
		String providerUserId = guides.require(e.getGuideId()).getUserId();
		return new Offering(OfferingType.EXPERIENCE, e.getId(), ProviderType.GUIDE, e.getGuideId(), providerUserId,
				e.getTitle(), e.getCity(), e.getPricePerPerson(), e.getCurrency(), Reservation.PriceUnit.PERSON,
				e.getDurationMinutes(), e.getMaxParticipants() == null ? 0 : e.getMaxParticipants(), null, null,
				e.getMinNoticeHours(), e.getMeetingPoint(), null);
	}

	/** The guide's own id is the offering's id; one client at a time (the group comes along). */
	private Offering privateTour(Guide g) {
		PrivateTour t = g.getPrivateTour() == null ? PrivateTour.disabled() : g.getPrivateTour();
		User account = users.requireAccountOf(g.getUserId());
		return new Offering(OfferingType.GUIDE, g.getId(), ProviderType.GUIDE, g.getId(), g.getUserId(),
				"Private tour with " + account.getFirstName(), g.getCity(), t.pricePerHour(),
				t.currency() == null ? "MAD" : t.currency(), Reservation.PriceUnit.HOUR, null, 1, t.minHours(),
				t.maxHours(), t.minNoticeHours() == null ? DEFAULT_NOTICE_HOURS : t.minNoticeHours(), null, null);
	}

	private static AppException notBookable(String message) {
		return new AppException(ErrorCode.BOOKING_NOT_BOOKABLE, message);
	}
}
