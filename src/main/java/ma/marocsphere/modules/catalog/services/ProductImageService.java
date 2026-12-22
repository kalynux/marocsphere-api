package ma.marocsphere.modules.catalog.services;

import java.util.List;

import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.core.images.ImageGallery;
import ma.marocsphere.core.images.ImageView;
import ma.marocsphere.modules.catalog.models.Product;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/** A product's images (ADR-001 § 8): the artisan's own product, then the shared gallery rules. */
@Service
public class ProductImageService {

	private final ProductService products;
	private final ImageGallery gallery;

	public ProductImageService(ProductService products, ImageGallery gallery) {
		this.products = products;
		this.gallery = gallery;
	}

	public List<ImageView> list(String userId, String productId) {
		return gallery.views(products.requireOwn(userId, productId).getImages());
	}

	public ImageView add(String userId, String productId, MultipartFile upload, boolean cover) {
		Product product = products.requireOwn(userId, productId);
		return gallery.view(gallery.add(product, folder(product), upload, cover, ErrorCode.PRODUCT_IMAGE_LIMIT_REACHED,
				products::save));
	}

	public ImageView replace(String userId, String productId, String imageId, MultipartFile upload) {
		Product product = products.requireOwn(userId, productId);
		return gallery.view(gallery.replace(product, folder(product), imageId, upload, products::save));
	}

	public void delete(String userId, String productId, String imageId) {
		gallery.delete(products.requireOwn(userId, productId), imageId, products::save);
	}

	public List<ImageView> setCover(String userId, String productId, String imageId) {
		return gallery.views(gallery.setCover(products.requireOwn(userId, productId), imageId, products::save));
	}

	public List<ImageView> reorder(String userId, String productId, List<String> imageIds) {
		return gallery.views(gallery.reorder(products.requireOwn(userId, productId), imageIds, products::save));
	}

	private static String folder(Product product) {
		return "products/" + product.getId();
	}
}
