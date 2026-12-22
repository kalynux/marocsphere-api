package ma.marocsphere.core.images;

import java.util.List;

/** A document that owns a list of images: products and experiences. */
public interface HasGallery {

	String getId();

	List<GalleryImage> getImages();

	void setImages(List<GalleryImage> images);
}
