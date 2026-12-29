package ma.marocsphere.modules.community.events;

import ma.marocsphere.modules.community.models.Post;

public final class CommunityEvents {

	private CommunityEvents() {
	}

	/** A post was hidden, by staff or by its reports, or its reason changed, or it is shown again. */
	public record PostModerated(Post post) {
	}
}
