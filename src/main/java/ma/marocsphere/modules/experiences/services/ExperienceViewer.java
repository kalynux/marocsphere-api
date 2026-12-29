package ma.marocsphere.modules.experiences.services;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import ma.marocsphere.core.images.ImageGallery;
import ma.marocsphere.core.images.ImageView;
import ma.marocsphere.modules.experiences.dto.ExperienceViews;
import ma.marocsphere.modules.experiences.dto.ExperienceViews.GuideRef;
import ma.marocsphere.modules.experiences.models.Experience;
import ma.marocsphere.modules.guides.models.Guide;
import ma.marocsphere.modules.guides.services.GuideService;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.services.UserService;
import org.springframework.stereotype.Component;

/** Turns experiences into answers: image URLs, and the guide behind each, looked up once per page. */
@Component
public class ExperienceViewer {

	private final ImageGallery gallery;
	private final GuideService guides;
	private final UserService users;

	public ExperienceViewer(ImageGallery gallery, GuideService guides, UserService users) {
		this.gallery = gallery;
		this.guides = guides;
		this.users = users;
	}

	public ExperienceViews.OwnExperience own(Experience e) {
		return new ExperienceViews.OwnExperience(e.getId(), e.getTitle(), e.getDescription(), e.getCategory(), e.getCity(),
				e.getMeetingPoint(), e.getDurationMinutes(), e.getLanguages(), e.getIncluded(), e.getNotIncluded(),
				e.getProgram(), e.getMaxParticipants(), e.getPricePerPerson(), e.getCurrency(), e.getMinNoticeHours(),
				e.getStatus(), e.getPublishedAt(), e.isPublic(), ExperienceRules.publishProblems(e),
				e.getHiddenAt(), e.getHiddenReason(), gallery.views(e.getImages()), coverUrl(e), coverSizes(e),
				e.getBookingsCount(), e.getCreatedAt(), e.getUpdatedAt());
	}

	public ExperienceViews.StaffExperience staff(Experience e) {
		return new ExperienceViews.StaffExperience(e.getId(), e.getTitle(), e.getDescription(), e.getCategory(),
				e.getCity(), e.getMeetingPoint(), e.getDurationMinutes(), e.getLanguages(), e.getIncluded(),
				e.getNotIncluded(), e.getProgram(), e.getMaxParticipants(), e.getPricePerPerson(), e.getCurrency(),
				e.getMinNoticeHours(), e.getStatus(), e.getPublishedAt(), e.isPublic(), e.isGuideListed(), e.getHiddenAt(),
				e.getHiddenReason(), e.getHiddenBy(), ExperienceRules.publishProblems(e), gallery.views(e.getImages()),
				coverUrl(e), coverSizes(e), guideRefs(List.of(e)).get(e.getGuideId()),
				e.getBookingsCount(), e.getCreatedAt(), e.getUpdatedAt(), e.getDeletedAt());
	}

	public List<ExperienceViews.StaffExperienceRow> staffRows(List<Experience> list) {
		Map<String, GuideRef> refs = guideRefs(list);
		return list.stream()
			.map(e -> new ExperienceViews.StaffExperienceRow(e.getId(), e.getTitle(), e.getCategory(), e.getCity(),
					e.getStatus(), e.getPublishedAt(), e.isPublic(), e.isGuideListed(), e.getHiddenAt(), e.getHiddenReason(),
					e.getHiddenBy(), e.getPricePerPerson(), e.getCurrency(), coverUrl(e), coverSizes(e),
					refs.get(e.getGuideId()), e.getCreatedAt(), e.getUpdatedAt()))
			.toList();
	}

	/** Only for a public experience: published ones always have the fields publishing requires. */
	public ExperienceViews.PublicExperience publicExperience(Experience e) {
		GuideRef guide = guideRefs(List.of(e)).get(e.getGuideId());
		return new ExperienceViews.PublicExperience(e.getId(), e.getTitle(), e.getDescription(), e.getCategory(),
				e.getCity(), e.getMeetingPoint(), e.getDurationMinutes(), e.getLanguages(), e.getIncluded(),
				e.getNotIncluded(), e.getProgram(), e.getMaxParticipants(), e.getPricePerPerson(), e.getCurrency(),
				e.getMinNoticeHours(), gallery.views(e.getImages()), coverUrl(e), coverSizes(e), guide,
				e.getBookingsCount(), e.getPublishedAt());
	}

	public List<ExperienceViews.ExperienceCard> cards(List<Experience> list) {
		Map<String, GuideRef> refs = guideRefs(list);
		return list.stream()
			.map(e -> new ExperienceViews.ExperienceCard(e.getId(), e.getTitle(), e.getCategory(), e.getCity(),
					coverUrl(e), coverSizes(e), e.getPricePerPerson(), e.getCurrency(), e.getDurationMinutes(),
					e.getMaxParticipants(), e.getLanguages(), refs.get(e.getGuideId()),
					e.getPublishedAt()))
			.toList();
	}

	private String coverUrl(Experience e) {
		return gallery.coverUrl(e.getImages());
	}

	private ImageView.Sizes coverSizes(Experience e) {
		return gallery.coverSizes(e.getImages());
	}

	private Map<String, GuideRef> guideRefs(List<Experience> list) {
		Map<String, Guide> byId = guides.findByIds(list.stream().map(Experience::getGuideId).toList());
		Map<String, User> people = users.findByIds(byId.values().stream().map(Guide::getUserId).toList());
		Map<String, GuideRef> refs = new HashMap<>();
		byId.values().forEach(g -> {
			User u = people.get(g.getUserId());
			refs.put(g.getId(), new GuideRef(g.getId(), u == null ? null : u.getFirstName(),
					u == null ? null : u.getLastName(), g.getCity(), g.getRatingAverage(), g.getRatingCount()));
		});
		return refs;
	}
}
