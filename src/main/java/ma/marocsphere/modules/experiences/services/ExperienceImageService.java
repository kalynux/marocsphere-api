package ma.marocsphere.modules.experiences.services;

import java.util.List;

import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.core.images.ImageGallery;
import ma.marocsphere.core.images.ImageView;
import ma.marocsphere.modules.experiences.models.Experience;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/** An experience's images (ADR-001 § 9, inventory #66–#69): the guide's own, the shared gallery rules. */
@Service
public class ExperienceImageService {

	private final ExperienceService experiences;
	private final ImageGallery gallery;

	public ExperienceImageService(ExperienceService experiences, ImageGallery gallery) {
		this.experiences = experiences;
		this.gallery = gallery;
	}

	public List<ImageView> list(String userId, String experienceId) {
		return gallery.views(experiences.requireOwn(userId, experienceId).getImages());
	}

	public ImageView add(String userId, String experienceId, MultipartFile upload, boolean cover) {
		Experience experience = experiences.requireOwn(userId, experienceId);
		return gallery.view(gallery.add(experience, folder(experience), upload, cover,
				ErrorCode.EXPERIENCE_IMAGE_LIMIT_REACHED, experiences::save));
	}

	public ImageView replace(String userId, String experienceId, String imageId, MultipartFile upload) {
		Experience experience = experiences.requireOwn(userId, experienceId);
		return gallery.view(gallery.replace(experience, folder(experience), imageId, upload, experiences::save));
	}

	public void delete(String userId, String experienceId, String imageId) {
		gallery.delete(experiences.requireOwn(userId, experienceId), imageId, experiences::save);
	}

	public List<ImageView> setCover(String userId, String experienceId, String imageId) {
		return gallery.views(gallery.setCover(experiences.requireOwn(userId, experienceId), imageId, experiences::save));
	}

	public List<ImageView> reorder(String userId, String experienceId, List<String> imageIds) {
		return gallery.views(gallery.reorder(experiences.requireOwn(userId, experienceId), imageIds, experiences::save));
	}

	private static String folder(Experience experience) {
		return "experiences/" + experience.getId();
	}
}
