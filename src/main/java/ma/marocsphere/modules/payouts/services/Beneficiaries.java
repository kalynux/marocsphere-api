package ma.marocsphere.modules.payouts.services;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

import ma.marocsphere.modules.artisans.models.Artisan;
import ma.marocsphere.modules.artisans.services.ArtisanService;
import ma.marocsphere.modules.bookings.models.ProviderType;
import ma.marocsphere.modules.guides.models.Guide;
import ma.marocsphere.modules.guides.services.GuideService;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.services.UserService;
import org.springframework.stereotype.Component;

/** Who gets paid: an artisan or a guide, by their profile id (3.12). */
@Component
public class Beneficiaries {

	/** A beneficiary's profile id and account. */
	public record Ref(ProviderType type, String id, String userId) {
	}

	private final ArtisanService artisans;
	private final GuideService guides;
	private final UserService users;

	public Beneficiaries(ArtisanService artisans, GuideService guides, UserService users) {
		this.artisans = artisans;
		this.guides = guides;
		this.users = users;
	}

	/** The signed-in artisan or guide. */
	public Ref own(ProviderType type, String userId) {
		return switch (type) {
			case ARTISAN -> new Ref(type, artisans.requireOwn(userId).getId(), userId);
			case GUIDE -> new Ref(type, guides.requireOwn(userId).getId(), userId);
		};
	}

	/** An artisan or guide by profile id; 404 when there is none. */
	public Ref require(ProviderType type, String id) {
		return switch (type) {
			case ARTISAN -> {
				Artisan a = artisans.require(id);
				yield new Ref(type, a.getId(), a.getUserId());
			}
			case GUIDE -> {
				Guide g = guides.require(id);
				yield new Ref(type, g.getId(), g.getUserId());
			}
		};
	}

	/** Display names by account id (unknown or closed accounts: no entry). */
	public Map<String, String> names(Collection<String> userIds) {
		Map<String, String> out = new HashMap<>();
		users.findByIds(userIds).forEach((id, u) -> {
			String name = name(u);
			if (name != null) {
				out.put(id, name);
			}
		});
		return out;
	}

	private static String name(User u) {
		if (u.getFirstName() == null && u.getLastName() == null) {
			return null;
		}
		return ((u.getFirstName() == null ? "" : u.getFirstName()) + " "
				+ (u.getLastName() == null ? "" : u.getLastName())).strip();
	}
}
