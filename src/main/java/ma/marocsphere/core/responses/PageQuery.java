package ma.marocsphere.core.responses;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/**
 * {@code ?page=1&limit=20}: the paging parameters of every list, like wi-mall. Pages count from
 * 1; {@code limit} is at most 100 (ADR-001 D-5). Bind it with {@code @Valid PageQuery paging} on a
 * controller method (a query-string object, no annotation needed).
 */
public record PageQuery(
		@Min(value = 1, message = "page starts at 1") Integer page,
		@Min(value = 1, message = "limit must be at least 1") @Max(value = 100, message = "limit is at most 100") Integer limit) {

	public static final int DEFAULT_LIMIT = 20;

	public int pageOrDefault() {
		return page == null ? 1 : page;
	}

	public int limitOrDefault() {
		return limit == null ? DEFAULT_LIMIT : limit;
	}

	public Pageable pageable(Sort sort) {
		return PageRequest.of(pageOrDefault() - 1, limitOrDefault(), sort);
	}
}
