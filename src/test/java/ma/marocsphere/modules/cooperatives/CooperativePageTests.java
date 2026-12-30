package ma.marocsphere.modules.cooperatives;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.common.PublicationStatus;
import ma.marocsphere.modules.catalog.models.Product;
import ma.marocsphere.modules.catalog.repositories.ProductRepository;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.support.ApiTest;
import ma.marocsphere.support.Pictures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockMultipartFile;

/** The cooperatives' pages: written and published by staff, read by everyone (D-211). */
class CooperativePageTests extends ApiTest {

	static final String STAFF = "/api/admin/cooperatives";

	static final String PUBLIC = "/api/public/cooperatives";

	static final String PAGE = """
			{"story":{"fr":"Potiers","en":"Potters","ar":"خزافون"},"crafts":["POTTERY","POTTERY"],"foundedYear":1998,
			 "memberCount":24,"phone":" ","email":"contact@example.test","website":"https://example.test",
			 "location":{"latitude":32.3,"longitude":-9.23}}""";

	@Autowired
	ProductRepository products;

	User admin;

	String id;

	@BeforeEach
	void aCooperative() throws Exception {
		admin = user(Role.ADMIN);
		id = cooperative("Al Amal", "Safi");
	}

	String cooperative(String name, String city) throws Exception {
		return read(postAs(admin, STAFF, "{\"name\":\"%s\",\"city\":\"%s\"}".formatted(name, city))
			.andExpect(status().isCreated()), "$.data.id");
	}

	void publish(String cooperativeId) throws Exception {
		putAs(admin, STAFF + "/" + cooperativeId + "/page", PAGE).andExpect(status().isOk());
		putAs(admin, STAFF + "/" + cooperativeId + "/publication", null).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.publishedAt").exists());
	}

	String artisanOf(String cooperativeId, String email) throws Exception {
		return read(postAs(admin, "/api/admin/artisans", """
				{"account":%s,"profile":{"craftCategory":"POTTERY","cooperativeId":"%s"}}"""
			.formatted(newAccount(email), cooperativeId)).andExpect(status().isCreated()), "$.data.id");
	}

	void product(String artisanId, String name) {
		Product p = new Product(artisanId);
		p.setName(name);
		p.setStatus(PublicationStatus.PUBLISHED);
		products.save(p);
	}

	String licence(String json) throws Exception {
		return read(postAs(admin, STAFF + "/" + id + "/licences", json).andExpect(status().isCreated()),
				"$.data.licences[-1].id");
	}

	@Test
	void nothingIsOnTheSiteBeforeStaffPublishIt() throws Exception {
		getAs(null, PUBLIC + "/" + id).andExpect(status().isNotFound());
		getAs(null, PUBLIC + "/" + id + "/products").andExpect(status().isNotFound());
		getAs(null, PUBLIC).andExpect(jsonPath("$.data", hasSize(0)));
		putAs(admin, STAFF + "/" + id + "/publication", null).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("COOPERATIVE_NOT_PUBLISHABLE"))
			.andExpect(jsonPath("$.error.details.missing", contains("story")));

		publish(id);
		getAs(null, PUBLIC + "/" + id).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.story.ar").value("خزافون"))
			.andExpect(jsonPath("$.data.crafts", contains("POTTERY")))
			.andExpect(jsonPath("$.data.foundedYear").value(1998))
			.andExpect(jsonPath("$.data.contact.phone").doesNotExist())
			.andExpect(jsonPath("$.data.contact.website").value("https://example.test"))
			.andExpect(jsonPath("$.data.location.latitude").value(32.3))
			.andExpect(jsonPath("$.data.verified").value(false));
		getAs(null, PUBLIC + "/search?q=amal").andExpect(jsonPath("$.data[0].hasPage").value(true));

		deleteAs(admin, STAFF + "/" + id + "/publication").andExpect(status().isOk());
		getAs(null, PUBLIC + "/" + id).andExpect(status().isNotFound());
	}

	@Test
	void aPublishedPageKeepsWhatItNeeds() throws Exception {
		publish(id);
		putAs(admin, STAFF + "/" + id + "/page", "{}").andExpect(status().isConflict());
		putAs(admin, STAFF + "/" + id, "{\"name\":\"Al Amal\"}").andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.details.missing", contains("city")));
		putAs(admin, STAFF + "/" + id, "{\"name\":\"Amal Safi\",\"city\":\"Safi\"}").andExpect(status().isOk());
		getAs(null, PUBLIC + "/" + id).andExpect(jsonPath("$.data.name").value("Amal Safi"))
			.andExpect(jsonPath("$.data.foundedYear").value(1998));
	}

	@Test
	void theListIsFilteredByCraftAndName() throws Exception {
		publish(id);
		publish(cooperative("Tifaout", "Agadir"));
		cooperative("Hidden", "Fès");
		getAs(null, PUBLIC).andExpect(jsonPath("$.data[*].name", contains("Al Amal", "Tifaout")));
		getAs(null, PUBLIC + "?q=tif").andExpect(jsonPath("$.data[*].name", contains("Tifaout")));
		getAs(null, PUBLIC + "?craft=POTTERY").andExpect(jsonPath("$.meta.total").value(2));
		getAs(null, PUBLIC + "?craft=ZELLIGE").andExpect(jsonPath("$.data", hasSize(0)));
	}

	@Test
	void itShowsWhatItsArtisansSell() throws Exception {
		publish(id);
		product(artisanOf(id, "a@example.test"), "Bowl");
		product(artisanOf(id, "b@example.test"), "Plate");
		product(artisanOf(cooperative("Tifaout", "Agadir"), "c@example.test"), "Oil");
		getAs(null, PUBLIC + "/" + id + "/products").andExpect(status().isOk())
			.andExpect(jsonPath("$.data[*].name", containsInAnyOrder("Bowl", "Plate")));
		getAs(null, PUBLIC + "/" + id + "/products?offering=WORKSHOP").andExpect(jsonPath("$.data", hasSize(0)));
		getAs(null, PUBLIC + "/" + id).andExpect(jsonPath("$.data.artisanCount").value(2));
		getAs(null, "/api/public/artisans?cooperativeId=" + id).andExpect(jsonPath("$.data[0].cooperative.hasPage").value(true));
	}

	@Test
	void aLicenceIsDeclaredThenVerifiedAndExpires() throws Exception {
		publish(id);
		String label = licence("{\"kind\":\"LABEL\",\"name\":\"Craft label\",\"expiresOn\":\"2099-01-01\"}");
		getAs(null, PUBLIC + "/" + id).andExpect(jsonPath("$.data.licences[0].state").value("DECLARED"))
			.andExpect(jsonPath("$.data.verified").value(false));

		String path = STAFF + "/" + id + "/licences/" + label;
		putAs(admin, path + "/verification", null).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.licences[0].verifiedByUserId").value(admin.getId()));
		getAs(null, PUBLIC + "/" + id).andExpect(jsonPath("$.data.licences[0].state").value("VERIFIED"))
			.andExpect(jsonPath("$.data.licences[0].verifiedOn").exists())
			.andExpect(jsonPath("$.data.licences[0].verifiedByUserId").doesNotExist())
			.andExpect(jsonPath("$.data.licences[0].id").doesNotExist())
			.andExpect(jsonPath("$.data.verified").value(true));

		deleteAs(admin, path + "/verification").andExpect(jsonPath("$.data.licences[0].state").value("DECLARED"));
		deleteAs(admin, path).andExpect(jsonPath("$.data.licences", hasSize(0)));
		deleteAs(admin, path).andExpect(status().isNotFound());

		String old = licence("{\"kind\":\"LICENCE\",\"name\":\"Old\",\"expiresOn\":\"2020-01-01\"}");
		putAs(admin, STAFF + "/" + id + "/licences/" + old + "/verification", null)
			.andExpect(jsonPath("$.data.licences[0].state").value("EXPIRED"));
		getAs(null, PUBLIC + "/" + id).andExpect(jsonPath("$.data.verified").value(false));
	}

	@Test
	void aPageHasACoverOrNone() throws Exception {
		publish(id);
		String path = STAFF + "/" + id + "/cover";
		MockMultipartFile file = new MockMultipartFile("file", "a.png", "image/png", Pictures.png(60, 40));
		for (int i = 0; i < 2; i++) {
			call(multipart(HttpMethod.PUT, path).file(file), admin).andExpect(status().isOk());
		}
		getAs(null, PUBLIC + "/" + id).andExpect(jsonPath("$.data.cover.page.width").value(60));
		deleteAs(admin, path).andExpect(status().isOk()).andExpect(jsonPath("$.data.cover").doesNotExist());
	}

	@Test
	void badValuesAreRefused() throws Exception {
		String path = STAFF + "/" + id + "/page";
		for (String bad : new String[] { "{\"website\":\"javascript:alert(1)\"}", "{\"email\":\"nobody\"}",
				"{\"story\":{\"fr\":\"a\",\"en\":\"a\"}}", "{\"location\":{\"latitude\":-9.2,\"longitude\":32.3}}" }) {
			putAs(admin, path, bad).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
		}
	}

	@Test
	void onlyStaffWithThePermissionWrite() throws Exception {
		getAs(user(Role.ADMIN_DATA), STAFF + "/" + id).andExpect(status().isOk());
		putAs(user(Role.ADMIN_DATA), STAFF + "/" + id + "/page", PAGE).andExpect(status().isForbidden());
		putAs(user(Role.ARTISAN), STAFF + "/" + id + "/publication", null).andExpect(status().isForbidden());
		getAs(null, STAFF + "/" + id).andExpect(status().isUnauthorized());
	}
}
