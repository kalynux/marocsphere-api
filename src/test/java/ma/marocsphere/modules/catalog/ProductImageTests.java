package ma.marocsphere.modules.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

import ma.marocsphere.config.StorageProperties;
import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.storage.ImageFile;
import ma.marocsphere.modules.artisans.models.Artisan;
import ma.marocsphere.modules.artisans.models.Craft;
import ma.marocsphere.modules.artisans.repositories.ArtisanRepository;
import ma.marocsphere.core.images.GalleryImage;
import ma.marocsphere.core.images.Photo;
import ma.marocsphere.modules.catalog.repositories.ProductRepository;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.support.ApiTest;
import ma.marocsphere.support.Pictures;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;

/** {@code /api/artisan/products/{id}/images} and serving the files back (3.3, inventory #88–#92). */
class ProductImageTests extends ApiTest {

	static final byte[] PNG = Pictures.png(60, 40);

	static final byte[] JPEG = Pictures.phoneJpeg(1200, 900, 6);

	@Autowired
	ArtisanRepository artisans;

	@Autowired
	ProductRepository products;

	@Autowired
	StorageProperties storage;

	User artisan;

	String productId;

	@BeforeEach
	void aProduct() throws Exception {
		artisan = user(Role.ARTISAN);
		artisans.save(new Artisan(artisan.getId(), Craft.POTTERY, "Safi", null, false));
		productId = read(postAs(artisan, "/api/artisan/products", """
				{"name":"Tajine","category":"POTTERY_CERAMICS","sale":{"enabled":true,"price":1000,"stock":1,
				 "weightGrams":500,"lengthCm":10,"widthCm":10,"heightCm":10}}""").andExpect(status().isCreated()),
				"$.data.id");
	}

	String images() {
		return "/api/artisan/products/" + productId + "/images";
	}

	ResultActions upload(User as, String path, byte[] bytes, String name) throws Exception {
		return call(multipart(path).file(new MockMultipartFile("file", name, "image/png", bytes)), as);
	}

	String add(byte[] bytes) throws Exception {
		return read(upload(artisan, images(), bytes, "a.png").andExpect(status().isCreated()), "$.data.id");
	}

	List<GalleryImage> stored() {
		return products.findById(productId).orElseThrow().getImages();
	}

	Path fileOf(String key) {
		return Path.of(storage.localDir()).resolve(key);
	}

	@Test
	void theFirstImageIsTheCoverAndIsServedBack() throws Exception {
		ResultActions r = upload(artisan, images(), PNG, "photo.png").andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.cover").value(true))
			.andExpect(jsonPath("$.data.url", startsWith("http://localhost/api/public/files/products/" + productId + "/")));
		String url = read(r, "$.data.url");
		GalleryImage image = stored().getFirst();
		assertThat(image.key()).endsWith(".webp");
		assertThat(fileOf(image.key())).exists();

		mvc.perform(get(url.substring("http://localhost".length()))).andExpect(status().isOk())
			.andExpect(content().contentType("image/webp"))
			.andExpect(content().bytes(Files.readAllBytes(fileOf(image.key()))))
			.andExpect(header().string("X-Content-Type-Options", "nosniff"))
			.andExpect(header().string("Content-Security-Policy", startsWith("default-src 'none'")))
			.andExpect(header().string("Referrer-Policy", "no-referrer"));
		mvc.perform(get("/api/public/files/products/" + productId + "/missing.png")).andExpect(status().isNotFound());

		// The type comes from the bytes: a JPEG named .png is read as a JPEG.
		upload(artisan, images(), JPEG, "lies.png").andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.cover").value(false))
			.andExpect(jsonPath("$.data.sizes.full.width").value(900));
		assertThat(stored().getLast().photo().original()).endsWith(".jpg");
		getAs(null, "/api/public/products/" + productId).andExpect(status().isNotFound());
		postAs(artisan, "/api/artisan/products/" + productId + "/publish", null);
		getAs(null, "/api/public/products/" + productId).andExpect(jsonPath("$.data.images", hasSize(2)))
			.andExpect(jsonPath("$.data.coverUrl").value(url));
		getAs(null, "/api/public/products").andExpect(jsonPath("$.data[0].coverUrl").value(url));
	}

	@Test
	void onlyImagesAreAccepted() throws Exception {
		upload(artisan, images(), "<svg onload='alert(1)'/>".getBytes(), "x.png").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("UPLOAD_NOT_AN_IMAGE"));
		upload(artisan, images(), new byte[0], "empty.png").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.file").exists());
		call(multipart(images()).file(new MockMultipartFile("photo", "a.png", "image/png", PNG)), artisan)
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.file").exists());
		byte[] big = Arrays.copyOf(PNG, ImageFile.MAX_BYTES + 1);
		upload(artisan, images(), big, "big.png").andExpect(status().isContentTooLarge())
			.andExpect(jsonPath("$.error.code").value("UPLOAD_TOO_LARGE"));
		assertThat(stored()).isEmpty();
	}

	@Test
	void aPhotoIsAnsweredInThreeSizesWithItsOwnPlaceInThePage() throws Exception {
		upload(artisan, images(), JPEG, "phone.jpg").andExpect(status().isCreated())
			// The phone was held upright: 1200 × 900 turned a quarter.
			.andExpect(jsonPath("$.data.sizes.card.width").value(480))
			.andExpect(jsonPath("$.data.sizes.card.height").value(640))
			.andExpect(jsonPath("$.data.sizes.page.width").value(900))
			.andExpect(jsonPath("$.data.sizes.page.height").value(1200));
		Photo photo = stored().getFirst().photo();
		String card = storage.base() + "/" + photo.card().key();
		String full = storage.base() + "/" + photo.full().key();
		postAs(artisan, "/api/artisan/products/" + productId + "/publish", null).andExpect(status().isOk());

		getAs(null, "/api/public/products").andExpect(jsonPath("$.data[0].coverSizes.card.url").value(card))
			.andExpect(jsonPath("$.data[0].coverUrl").value(full));
		getAs(null, "/api/public/products/" + productId).andExpect(jsonPath("$.data.coverSizes.card.url").value(card))
			.andExpect(jsonPath("$.data.images[0].sizes.full.url").value(full))
			.andExpect(jsonPath("$.data.images[0].url").value(full));
		getAs(artisan, "/api/artisan/products").andExpect(jsonPath("$.data[0].coverSizes.card.url").value(card));
	}

	@Test
	void theOriginalIsKeptButItsAddressIsGivenToNobody() throws Exception {
		String uploaded = body(upload(artisan, images(), JPEG, "phone.jpg"));
		postAs(artisan, "/api/artisan/products/" + productId + "/publish", null).andExpect(status().isOk());
		String original = stored().getFirst().photo().original();
		assertThat(Files.readAllBytes(fileOf(original))).isEqualTo(JPEG);

		User admin = user(Role.ADMIN);
		String name = original.substring(original.lastIndexOf('/') + 1, original.lastIndexOf('.'));
		for (String answer : List.of(uploaded, body(getAs(artisan, images())), body(getAs(artisan, "/api/artisan/products")),
				body(getAs(artisan, "/api/artisan/products/" + productId)), body(getAs(null, "/api/public/products")),
				body(getAs(null, "/api/public/products/" + productId)), body(getAs(admin, "/api/admin/products")),
				body(getAs(admin, "/api/admin/products/" + productId)))) {
			assertThat(answer).contains("\"success\":true", ".webp").doesNotContain("original", name);
		}
		mvc.perform(get("/api/public/files/" + stored().getFirst().key())).andExpect(status().isOk());
		mvc.perform(get("/api/public/files/" + original)).andExpect(status().isNotFound());
	}

	private static String body(ResultActions r) throws Exception {
		return r.andReturn().getResponse().getContentAsString();
	}

	@Test
	void anImageStoredBeforeTheSizesStillShowsAndGoes() throws Exception {
		String id = new ObjectId().toHexString();
		String key = "products/" + productId + "/before.png";
		Files.createDirectories(fileOf(key).getParent());
		Files.write(fileOf(key), PNG);
		mongo.updateFirst(Query.query(Criteria.where("_id").is(new ObjectId(productId))), new Update().set("images",
				List.of(new Document("id", id).append("key", key).append("cover", true))), "products");

		getAs(artisan, images()).andExpect(jsonPath("$.data[0].url").value(storage.base() + "/" + key))
			.andExpect(jsonPath("$.data[0].sizes").doesNotExist());
		getAs(artisan, "/api/artisan/products").andExpect(jsonPath("$.data[0].coverSizes").doesNotExist());
		call(multipart(HttpMethod.PUT, images() + "/" + id).file(new MockMultipartFile("file", "b.png", "image/png", PNG)), artisan)
			.andExpect(jsonPath("$.data.sizes.card.width").value(60));
		assertThat(fileOf(key)).doesNotExist();
	}

	@Test
	void aPhotoThatCannotBeReadIsRefusedAndNothingIsStored() throws Exception {
		upload(artisan, images(), Arrays.copyOf(JPEG, JPEG.length / 2), "cut.jpg").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("UPLOAD_IMAGE_UNREADABLE"));
		upload(artisan, images(), Pictures.progressiveJpeg(5100, 5000), "huge.jpg").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("UPLOAD_IMAGE_TOO_MANY_PIXELS"))
			.andExpect(jsonPath("$.error.details.maxMegapixels").value(25))
			.andExpect(jsonPath("$.error.details.width").value(5100));
		assertThat(stored()).isEmpty();
		assertThat(fileOf("products/" + productId)).doesNotExist();
		assertThat(fileOf("originals/products/" + productId)).doesNotExist();
	}

	@Test
	void atMostTenImages() throws Exception {
		for (int i = 0; i < 10; i++) {
			add(PNG);
		}
		upload(artisan, images(), PNG, "eleven.png").andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("PRODUCT_IMAGE_LIMIT_REACHED"));
		assertThat(stored()).hasSize(10);
		assertThat(stored().stream().filter(GalleryImage::cover)).hasSize(1);
	}

	@Test
	void coverMovesAndAlwaysExistsOnce() throws Exception {
		String first = add(PNG);
		String second = add(PNG);
		String third = read(call(multipart(images() + "?cover=true").file(new MockMultipartFile("file", "c.png", "image/png", PNG)),
				artisan).andExpect(jsonPath("$.data.cover").value(true)), "$.data.id");
		assertThat(stored().stream().filter(GalleryImage::cover).map(GalleryImage::id)).containsExactly(third);

		putAs(artisan, images() + "/" + second + "/cover", null).andExpect(status().isOk())
			.andExpect(jsonPath("$.data[?(@.cover==true)].id").value(second));
		deleteAs(artisan, images() + "/" + second).andExpect(status().isOk());
		assertThat(stored().stream().filter(GalleryImage::cover).map(GalleryImage::id)).containsExactly(first);
		putAs(artisan, images() + "/nope/cover", null).andExpect(status().isNotFound());
	}

	@Test
	void replacingAnImageSwapsTheFile() throws Exception {
		String id = add(PNG);
		String oldKey = stored().getFirst().key();
		String oldOriginal = stored().getFirst().photo().original();
		call(multipart(HttpMethod.PUT, images() + "/" + id).file(new MockMultipartFile("file", "b.jpg", "image/jpeg", JPEG)),
				artisan)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.id").value(id))
			.andExpect(jsonPath("$.data.cover").value(true));
		String newKey = stored().getFirst().key();
		assertThat(newKey).isNotEqualTo(oldKey).endsWith(".webp");
		assertThat(fileOf(oldKey)).doesNotExist();
		assertThat(fileOf(oldOriginal)).doesNotExist();
		assertThat(Files.readAllBytes(fileOf(stored().getFirst().photo().original()))).isEqualTo(JPEG);
	}

	@Test
	void deletingAnImageOrTheProductRemovesTheFiles() throws Exception {
		String a = add(PNG);
		add(JPEG);
		String keyA = stored().getFirst().key();
		deleteAs(artisan, images() + "/" + a).andExpect(status().isOk());
		assertThat(fileOf(keyA)).doesNotExist();
		Photo b = stored().getFirst().photo();
		List<String> filesOfB = List.of(b.original(), b.card().key(), b.page().key(), b.full().key());
		assertThat(filesOfB).allSatisfy(key -> assertThat(fileOf(key)).exists());
		deleteAs(artisan, "/api/artisan/products/" + productId).andExpect(status().isOk());
		assertThat(filesOfB).allSatisfy(key -> assertThat(fileOf(key)).doesNotExist());
		assertThat(products.findById(productId).orElseThrow().getImages()).isEmpty();
	}

	@Test
	void imagesCanBeReordered() throws Exception {
		String a = add(PNG);
		String b = add(PNG);
		String c = add(PNG);
		putAs(artisan, images() + "/order", "{\"imageIds\":[\"%s\",\"%s\",\"%s\"]}".formatted(c, a, b))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data[*].id", contains(c, a, b)));
		getAs(artisan, images()).andExpect(jsonPath("$.data[*].id", contains(c, a, b)));
		putAs(artisan, images() + "/order", "{\"imageIds\":[\"%s\",\"%s\"]}".formatted(c, a))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.imageIds").exists());
		putAs(artisan, images() + "/order", "{\"imageIds\":[\"%s\",\"%s\",\"%s\"]}".formatted(c, c, a))
			.andExpect(status().isBadRequest());
	}

	@Test
	void anotherArtisanCannotTouchMyImages() throws Exception {
		String id = add(PNG);
		User other = user(Role.ARTISAN);
		artisans.save(new Artisan(other.getId(), Craft.LEATHERWORK, "Fès", null, false));
		upload(other, images(), PNG, "x.png").andExpect(status().isNotFound());
		deleteAs(other, images() + "/" + id).andExpect(status().isNotFound());
		getAs(other, images()).andExpect(status().isNotFound());
		upload(user(Role.CLIENT), images(), PNG, "x.png").andExpect(status().isForbidden());
		upload(null, images(), PNG, "x.png").andExpect(status().isUnauthorized());
		assertThat(stored()).hasSize(1);
	}
}
