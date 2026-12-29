package ma.marocsphere.modules.reviews.services;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

import ma.marocsphere.modules.artisans.models.Artisan;
import ma.marocsphere.modules.artisans.services.ArtisanService;
import ma.marocsphere.modules.bookings.models.ProviderType;
import ma.marocsphere.modules.bookings.services.ReservationService;
import ma.marocsphere.modules.guides.models.Guide;
import ma.marocsphere.modules.guides.services.GuideService;
import ma.marocsphere.modules.reviews.dto.ReviewDtos;
import ma.marocsphere.modules.reviews.models.Review;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.models.UserStatus;
import ma.marocsphere.modules.users.services.UserService;
import org.springframework.stereotype.Component;

/** Builds the review views; a list costs one lookup of accounts. */
@Component
public class ReviewViewer {

	private final UserService users;
	private final ArtisanService artisans;
	private final GuideService guides;

	public ReviewViewer(UserService users, ArtisanService artisans, GuideService guides) {
		this.users = users;
		this.artisans = artisans;
		this.guides = guides;
	}

	public List<ReviewDtos.PublicReview> publics(List<Review> list) {
		Map<String, User> people = users.findByIds(list.stream().map(Review::getClientUserId).toList());
		return list.stream()
			.map(r -> new ReviewDtos.PublicReview(r.getId(), r.getRating(), r.getComment(),
					shortName(people.get(r.getClientUserId())), r.getCreatedAt(), r.getUpdatedAt()))
			.toList();
	}

	public ReviewDtos.OwnReview own(Review r) {
		return owns(List.of(r)).getFirst();
	}

	public List<ReviewDtos.OwnReview> owns(List<Review> list) {
		Map<String, User> people = users.findByIds(list.stream().map(Review::getTargetUserId).toList());
		return list.stream()
			.map(r -> new ReviewDtos.OwnReview(r.getId(), target(r, people), r.getRating(), r.getComment(),
					r.isHidden(), r.getHiddenReason(), r.getCreatedAt(), r.getUpdatedAt()))
			.toList();
	}

	/** Without the closed accounts: they have no name and no page left. */
	public List<ReviewDtos.ToWrite> toWrite(List<ReservationService.CompletedWith> list) {
		Map<String, Artisan> byArtisan = artisans.findByIds(ids(list, ProviderType.ARTISAN));
		Map<String, Guide> byGuide = guides.findByIds(ids(list, ProviderType.GUIDE));
		Map<String, User> people = users.findByIds(Stream
			.concat(byArtisan.values().stream().map(Artisan::getUserId), byGuide.values().stream().map(Guide::getUserId))
			.toList());
		return list.stream().map(c -> {
			String userId = switch (c.providerType()) {
				case ARTISAN -> byArtisan.containsKey(c.providerId()) ? byArtisan.get(c.providerId()).getUserId() : null;
				case GUIDE -> byGuide.containsKey(c.providerId()) ? byGuide.get(c.providerId()).getUserId() : null;
			};
			User person = userId == null ? null : people.get(userId);
			if (person == null || person.getStatus() == UserStatus.CLOSED) {
				return null;
			}
			return new ReviewDtos.ToWrite(new ReviewDtos.Target(c.providerType(), c.providerId(), fullName(person)),
					c.lastEndAt());
		}).filter(Objects::nonNull).toList();
	}

	public ReviewDtos.AdminReview admin(Review r) {
		return admins(List.of(r)).getFirst();
	}

	public List<ReviewDtos.AdminReview> admins(List<Review> list) {
		Map<String, User> people = users.findByIds(list.stream()
			.flatMap(r -> Stream.of(r.getClientUserId(), r.getTargetUserId()))
			.toList());
		return list.stream().map(r -> {
			User author = people.get(r.getClientUserId());
			return new ReviewDtos.AdminReview(r.getId(), target(r, people),
					new ReviewDtos.Author(r.getClientId(), r.getClientUserId(), fullName(author),
							author == null ? null : author.getEmail()),
					r.getRating(), r.getComment(), r.getHiddenAt(), r.getHiddenReason(), r.getHiddenBy(),
					r.getCreatedAt(), r.getUpdatedAt());
		}).toList();
	}

	private static ReviewDtos.Target target(Review r, Map<String, User> people) {
		return new ReviewDtos.Target(r.getTargetType(), r.getTargetId(), fullName(people.get(r.getTargetUserId())));
	}

	private static List<String> ids(List<ReservationService.CompletedWith> list, ProviderType type) {
		return list.stream().filter(c -> c.providerType() == type).map(ReservationService.CompletedWith::providerId).toList();
	}

	/** "Amina B.": the first name and the initial of the last; null when there is no name (closed account). */
	public static String shortName(User u) {
		if (u == null || u.getFirstName() == null || u.getFirstName().isBlank()) {
			return null;
		}
		String last = u.getLastName() == null || u.getLastName().isBlank() ? ""
				: " " + Character.toString(u.getLastName().strip().codePointAt(0)).toUpperCase() + ".";
		return u.getFirstName().strip() + last;
	}

	public static String fullName(User u) {
		if (u == null || (u.getFirstName() == null && u.getLastName() == null)) {
			return null;
		}
		String first = u.getFirstName() == null ? "" : u.getFirstName();
		String last = u.getLastName() == null ? "" : u.getLastName();
		return (first + " " + last).strip();
	}
}
