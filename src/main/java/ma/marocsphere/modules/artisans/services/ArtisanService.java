package ma.marocsphere.modules.artisans.services;

import java.util.Optional;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.modules.artisans.models.Artisan;
import ma.marocsphere.modules.artisans.repositories.ArtisanRepository;
import ma.marocsphere.modules.users.services.AccountProfile;
import org.springframework.stereotype.Service;

/** Artisan profiles. Sign-up creates one; the artisan's own and admin endpoints come in 3.2. */
@Service
public class ArtisanService implements AccountProfile {

	private final ArtisanRepository artisans;

	public ArtisanService(ArtisanRepository artisans) {
		this.artisans = artisans;
	}

	/** {@code cooperativeId} null = independent. */
	public Artisan createFor(String userId, String craftCategory, String city, String cooperativeId,
			boolean exportEligible) {
		return artisans.save(new Artisan(userId, craftCategory, city, cooperativeId, exportEligible));
	}

	@Override
	public Role role() {
		return Role.ARTISAN;
	}

	@Override
	public Optional<String> profileId(String userId) {
		return artisans.findByUserId(userId).map(Artisan::getId);
	}

	/**
	 * The pick-up address is a home; the bio may name the person. Craft and city stay: they say
	 * nothing about who it was, and past orders show them.
	 */
	@Override
	public void anonymise(String userId) {
		artisans.findByUserId(userId).ifPresent(artisan -> {
			artisan.setBio(null);
			artisan.setPickupAddress(null);
			artisans.save(artisan);
		});
	}
}
