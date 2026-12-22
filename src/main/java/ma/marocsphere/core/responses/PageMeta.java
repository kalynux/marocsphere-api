package ma.marocsphere.core.responses;

import org.springframework.data.domain.Page;

/**
 * Pagination metadata: {@code { total, page, limit, pages }}. Pages are numbered from 1,
 * like wi-mall (Spring Data numbers them from 0 — {@link #from(Page)} converts).
 */
public record PageMeta(long total, int page, int limit, int pages) {

	public static PageMeta of(long total, int page, int limit) {
		int pages = limit <= 0 ? 0 : (int) Math.ceil((double) total / limit);
		return new PageMeta(total, page, limit, pages);
	}

	public static PageMeta from(Page<?> page) {
		return new PageMeta(page.getTotalElements(), page.getNumber() + 1, page.getSize(), page.getTotalPages());
	}
}
