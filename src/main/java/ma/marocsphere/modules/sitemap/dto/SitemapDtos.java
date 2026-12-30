package ma.marocsphere.modules.sitemap.dto;

import java.time.Instant;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/** The pages for search engines (launch plan P4.4, D-96). */
public final class SitemapDtos {

	private SitemapDtos() {
	}

	/** The kinds of pages, each with its own address on the site. */
	public enum PageType {
		PRODUCT, EXPERIENCE, ARTISAN, GUIDE, LANDMARK, COOPERATIVE
	}

	/** One page: whose it is, and when that last changed. Nothing else: the page says the rest. */
	public record Entry(String id, Instant updatedAt) {
	}

	/** The paging of the other lists, with more per page: an entry is two short values. */
	public record Paging(
			@Min(value = 1, message = "page starts at 1") @Max(value = 1_000_000, message = "page is at most 1000000") Integer page,
			@Min(value = 1, message = "limit must be at least 1") @Max(value = MAX_LIMIT, message = "limit is at most 1000") Integer limit) {

		public static final int MAX_LIMIT = 1000;

		public Pageable pageable(Sort sort) {
			return PageRequest.of(page == null ? 0 : page - 1, limit == null ? MAX_LIMIT : limit, sort);
		}
	}
}
