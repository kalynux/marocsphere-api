package ma.marocsphere.modules.guides.services;

import java.util.List;
import java.util.Optional;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.modules.guides.models.Guide;
import ma.marocsphere.modules.guides.models.PrivateTour;
import ma.marocsphere.modules.guides.repositories.GuideRepository;
import ma.marocsphere.modules.users.services.AccountProfile;
import org.springframework.stereotype.Service;

/** Guide profiles. Sign-up creates one; the guide's own and admin endpoints come in 3.2. */
@Service
public class GuideService implements AccountProfile {

	private final GuideRepository guides;

	public GuideService(GuideRepository guides) {
		this.guides = guides;
	}

	public Guide createFor(String userId, String city, List<String> languages) {
		return guides.save(new Guide(userId, city, languages));
	}

	@Override
	public Role role() {
		return Role.GUIDE;
	}

	@Override
	public Optional<String> profileId(String userId) {
		return guides.findByUserId(userId).map(Guide::getId);
	}

	/** Bio and licence number identify the person; the guide is no longer bookable. */
	@Override
	public void anonymise(String userId) {
		guides.findByUserId(userId).ifPresent(guide -> {
			guide.setBio(null);
			guide.setLicenseNumber(null);
			guide.setAvailable(false);
			PrivateTour tour = guide.getPrivateTour();
			if (tour != null) {
				guide.setPrivateTour(new PrivateTour(false, tour.pricePerHour(), tour.currency(), tour.minHours(),
						tour.maxHours(), tour.minNoticeHours()));
			}
			guides.save(guide);
		});
	}
}
