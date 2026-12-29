package ma.marocsphere.modules.sitemap.controllers;

import java.util.List;

import jakarta.validation.Valid;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.core.responses.PageMeta;
import ma.marocsphere.modules.sitemap.dto.SitemapDtos;
import ma.marocsphere.modules.sitemap.services.SitemapService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** {@code /api/public/sitemap}: the landing site's server writes {@code sitemap.xml} from it (P4.4, D-96). */
@RestController
@RequestMapping("/api/public/sitemap")
public class PublicSitemapController {

	/** A change to an item never moves it. */
	static final Sort BY_CREATION = Sort.by("id");

	private final SitemapService sitemap;

	public PublicSitemapController(SitemapService sitemap) {
		this.sitemap = sitemap;
	}

	/** {@code ?page=1&limit=1000}. */
	@GetMapping("/{type}")
	public ApiResponse<List<SitemapDtos.Entry>> pages(@PathVariable SitemapDtos.PageType type,
			@Valid SitemapDtos.Paging paging) {
		Page<SitemapDtos.Entry> page = sitemap.pages(type, paging.pageable(BY_CREATION));
		return ApiResponse.page(page.getContent(), PageMeta.from(page));
	}
}
