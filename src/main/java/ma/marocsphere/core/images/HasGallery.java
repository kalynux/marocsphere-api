package ma.marocsphere.core.images;

import java.util.List;

/** A document that owns a list of images: products, experiences and posts. */
public interface HasGallery {

	String getId();

	List<GalleryImage> getImages();

	void setImages(List<GalleryImage> images);
}
