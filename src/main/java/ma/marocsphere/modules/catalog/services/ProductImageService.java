package ma.marocsphere.modules.catalog.services;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.core.storage.ImageFile;
import ma.marocsphere.core.storage.StoredFiles;
import ma.marocsphere.modules.catalog.models.Product;
import ma.marocsphere.modules.catalog.models.ProductImage;
import org.bson.types.ObjectId;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * A product's images (ADR-001 § 8): at most 10, exactly one cover once there is one, the list
 * order is the display order. The file is stored first and the product saved after; when the
 * save fails the new file is removed again, and a replaced or deleted file is removed only once
 * the product no longer points at it.
 */
@Service
public class ProductImageService {

	private final ProductService products;
	private final StoredFiles files;

	public ProductImageService(ProductService products, StoredFiles files) {
		this.products = products;
		this.files = files;
	}

	public List<ProductImage> list(String userId, String productId) {
		return products.requireOwn(userId, productId).getImages();
	}

	/** Adds one image at the end. The first image, or one sent with {@code cover=true}, is the cover. */
	public ProductImage add(String userId, String productId, MultipartFile upload, boolean cover) {
		Product product = products.requireOwn(userId, productId);
		if (product.getImages().size() >= Product.MAX_IMAGES) {
			throw new AppException(ErrorCode.PRODUCT_IMAGE_LIMIT_REACHED);
		}
		ImageFile image = read(upload);
		String key = files.putImage(folder(product), image);
		List<ProductImage> list = new ArrayList<>(product.getImages());
		boolean isCover = list.isEmpty() || cover;
		if (isCover) {
			list.replaceAll(i -> i.withCover(false));
		}
		ProductImage added = new ProductImage(new ObjectId().toHexString(), key, isCover);
		list.add(added);
		saveOrUndo(product, list, key);
		return added;
	}

	/** Replaces the file of one image; its place and cover flag stay. */
	public ProductImage replace(String userId, String productId, String imageId, MultipartFile upload) {
		Product product = products.requireOwn(userId, productId);
		List<ProductImage> list = new ArrayList<>(product.getImages());
		int index = indexOf(list, imageId);
		ImageFile image = read(upload);
		String key = files.putImage(folder(product), image);
		String old = list.get(index).key();
		ProductImage replaced = list.get(index).withKey(key);
		list.set(index, replaced);
		saveOrUndo(product, list, key);
		files.deleteQuietly(old);
		return replaced;
	}

	/** Removing the cover makes the first remaining image the cover. */
	public void delete(String userId, String productId, String imageId) {
		Product product = products.requireOwn(userId, productId);
		List<ProductImage> list = new ArrayList<>(product.getImages());
		ProductImage removed = list.remove(indexOf(list, imageId));
		if (removed.cover() && !list.isEmpty()) {
			list.set(0, list.get(0).withCover(true));
		}
		product.setImages(list);
		products.save(product);
		files.deleteQuietly(removed.key());
	}

	public List<ProductImage> setCover(String userId, String productId, String imageId) {
		Product product = products.requireOwn(userId, productId);
		List<ProductImage> list = new ArrayList<>(product.getImages());
		indexOf(list, imageId);
		list.replaceAll(i -> i.withCover(i.id().equals(imageId)));
		product.setImages(list);
		return products.save(product).getImages();
	}

	/** {@code imageIds} must name every image exactly once. */
	public List<ProductImage> reorder(String userId, String productId, List<String> imageIds) {
		Product product = products.requireOwn(userId, productId);
		List<ProductImage> current = product.getImages();
		if (imageIds.size() != current.size() || new HashSet<>(imageIds).size() != imageIds.size()) {
			throw invalidOrder();
		}
		List<ProductImage> ordered = new ArrayList<>();
		for (String id : imageIds) {
			ordered.add(current.get(indexOrInvalid(current, id)));
		}
		product.setImages(ordered);
		return products.save(product).getImages();
	}

	// ── Helpers ──────────────────────────────────────────────────────────────

	private void saveOrUndo(Product product, List<ProductImage> list, String newKey) {
		product.setImages(list);
		try {
			products.save(product);
		}
		catch (RuntimeException ex) {
			files.deleteQuietly(newKey);
			throw ex;
		}
	}

	/** The bytes decide the type: a renamed text file is not an image. */
	static ImageFile read(MultipartFile upload) {
		if (upload == null || upload.isEmpty()) {
			throw new AppException(ErrorCode.VALIDATION_ERROR, ErrorCode.VALIDATION_ERROR.defaultMessage(),
					Map.of("fields", Map.of("file", "An image file is required (multipart field file)")));
		}
		if (upload.getSize() > ImageFile.MAX_BYTES) {
			throw new AppException(ErrorCode.UPLOAD_TOO_LARGE);
		}
		byte[] bytes;
		try {
			bytes = upload.getBytes();
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
		return ImageFile.sniff(bytes).map(type -> new ImageFile(bytes, type))
			.orElseThrow(() -> new AppException(ErrorCode.UPLOAD_NOT_AN_IMAGE));
	}

	private static String folder(Product product) {
		return "products/" + product.getId();
	}

	private static int indexOf(List<ProductImage> list, String imageId) {
		for (int i = 0; i < list.size(); i++) {
			if (list.get(i).id().equals(imageId)) {
				return i;
			}
		}
		throw new AppException(ErrorCode.NOT_FOUND, "Image not found");
	}

	private static int indexOrInvalid(List<ProductImage> list, String imageId) {
		for (int i = 0; i < list.size(); i++) {
			if (list.get(i).id().equals(imageId)) {
				return i;
			}
		}
		throw invalidOrder();
	}

	private static AppException invalidOrder() {
		return new AppException(ErrorCode.VALIDATION_ERROR, ErrorCode.VALIDATION_ERROR.defaultMessage(),
				Map.of("fields", Map.of("imageIds", "List every image id of the product exactly once")));
	}
}
