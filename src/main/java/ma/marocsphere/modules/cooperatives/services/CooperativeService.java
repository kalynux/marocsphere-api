package ma.marocsphere.modules.cooperatives.services;

import java.util.Optional;

import ma.marocsphere.core.text.NameKey;
import ma.marocsphere.modules.cooperatives.models.Cooperative;
import ma.marocsphere.modules.cooperatives.repositories.CooperativeRepository;
import org.bson.types.ObjectId;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

/** Cooperatives. The admin CRUD and merge come in 3.2; sign-up uses {@link #findOrCreate} (D-37). */
@Service
public class CooperativeService {

	private final CooperativeRepository cooperatives;

	public CooperativeService(CooperativeRepository cooperatives) {
		this.cooperatives = cooperatives;
	}

	public Optional<Cooperative> findById(String id) {
		if (id == null || !ObjectId.isValid(id)) {
			return Optional.empty();
		}
		return cooperatives.findById(id);
	}

	/**
	 * The cooperative with this name, ignoring case, accents, spaces and punctuation; created
	 * if there is none. Two sign-ups typing the same new name at once get the same cooperative:
	 * the unique index on {@code nameKey} (M0002) rejects the second insert, which then reads the
	 * first one's.
	 *
	 * <p>Runs outside any transaction on purpose: a duplicate-key error would abort it. A
	 * cooperative left behind by a sign-up that then fails is harmless (admins merge or delete).
	 *
	 * @return empty when the name has no letters or digits at all
	 */
	public Optional<Cooperative> findOrCreate(String name, String city, String createdByUserId) {
		String key = NameKey.of(name);
		if (key.isEmpty()) {
			return Optional.empty();
		}
		Optional<Cooperative> existing = cooperatives.findByNameKey(key);
		if (existing.isPresent()) {
			return existing;
		}
		try {
			return Optional.of(cooperatives.insert(new Cooperative(name.trim(), key, blankToNull(city), createdByUserId)));
		}
		catch (DuplicateKeyException raced) {
			return cooperatives.findByNameKey(key);
		}
	}

	private static String blankToNull(String s) {
		return s == null || s.isBlank() ? null : s.trim();
	}
}
