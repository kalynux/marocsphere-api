package ma.marocsphere.modules.landmarks;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.List;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.database.Collections;
import ma.marocsphere.modules.landmarks.models.Landmark;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.support.ApiTest;
import ma.marocsphere.support.SimultaneousSaves;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;

/** Landmarks, public and admin, and the CSV import (3.8, inventory #95–#101, D-60, D-61). */
class LandmarkApiTests extends ApiTest {

	static final String HEADER = "name,category,zone,latitude,longitude,price_category,entry_price_mad,description,unesco\n";

	@Autowired
	ConfigurableApplicationContext context;

	User admin;

	@BeforeEach
	void anAdmin() {
		admin = user(Role.ADMIN);
	}

	static String landmark(String name, String category, String zone, double lat, double lng, long fee, boolean unesco,
			String description) {
		return """
				{"name":"%s","category":"%s","zone":"%s","latitude":%s,"longitude":%s,"entryFee":%d,"unesco":%s,
				 "description":%s,"historicalPeriod":"Médiévale"}"""
			.formatted(name, category, zone, lat, lng, fee, unesco, description == null ? "null" : "\"" + description + "\"");
	}

	String create(String json) throws Exception {
		return read(postAs(admin, "/api/admin/landmarks", json).andExpect(status().isCreated()), "$.data.id");
	}

	ResultActions importCsv(User as, String csv) throws Exception {
		return call(multipart("/api/admin/landmarks/import-csv")
			.file(new MockMultipartFile("file", "landmarks.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8))), as);
	}

	void fourLandmarks() throws Exception {
		create(landmark("Jemaa el-Fna", "SQUARE", "Marrakech", 31.6258, -7.9891, 0, true, "Conteurs le soir"));
		create(landmark("Palais de la Bahia", "PALACE", "Marrakech", 31.6216, -7.9831, 10_000, true, null));
		create(landmark("Université Al Quaraouiyine", "MONUMENT", "Fès", 34.0646, -4.9733, 0, true, null));
		create(landmark("Mosquée Hassan II", "MOSQUE", "Casablanca", 33.6084, -7.6326, 14_000, false,
				"Sur l'océan Atlantique"));
	}

	@Test
	void anyoneListsFiltersAndMapsLandmarks() throws Exception {
		fourLandmarks();

		mvc.perform(get("/api/public/landmarks"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.meta.total").value(4))
			.andExpect(jsonPath("$.data[0].name").value("Jemaa el-Fna"))
			.andExpect(jsonPath("$.data[0].latitude").value(31.6258))
			.andExpect(jsonPath("$.data[0].longitude").value(-7.9891))
			.andExpect(jsonPath("$.data[0].priceCategory").value("FREE"))
			.andExpect(jsonPath("$.data[3].name").value("Université Al Quaraouiyine"));
		mvc.perform(get("/api/public/landmarks?zone=FES"))
			.andExpect(jsonPath("$.data", hasSize(1)))
			.andExpect(jsonPath("$.data[0].zone").value("Fès"));
		mvc.perform(get("/api/public/landmarks?category=PALACE"))
			.andExpect(jsonPath("$.data", hasSize(1)))
			.andExpect(jsonPath("$.data[0].priceCategory").value("LOW"))
			.andExpect(jsonPath("$.data[0].entryFee").value(10_000));
		mvc.perform(get("/api/public/landmarks?unesco=true")).andExpect(jsonPath("$.meta.total").value(3));
		mvc.perform(get("/api/public/landmarks?q=atlantique"))
			.andExpect(jsonPath("$.data", hasSize(1)))
			.andExpect(jsonPath("$.data[0].name").value("Mosquée Hassan II"));
		mvc.perform(get("/api/public/landmarks?q=universite"))
			.andExpect(jsonPath("$.data", hasSize(1)))
			.andExpect(jsonPath("$.data[0].zone").value("Fès"));
		mvc.perform(get("/api/public/landmarks?near=31.6258,-7.9891&radiusKm=5"))
			.andExpect(jsonPath("$.meta.total").value(2));
		mvc.perform(get("/api/public/landmarks?near=nowhere"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.near").exists());
		mvc.perform(get("/api/public/landmarks?radiusKm=5"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.radiusKm").exists());
		mvc.perform(get("/api/public/landmarks?category=CASTLE")).andExpect(status().isBadRequest());

		mvc.perform(get("/api/public/landmarks/map?zone=marrakech"))
			.andExpect(jsonPath("$.data", hasSize(2)))
			.andExpect(jsonPath("$.data[0].latitude").value(31.6258))
			.andExpect(jsonPath("$.data[0].description").doesNotExist());
		mvc.perform(get("/api/public/landmarks/zones"))
			.andExpect(jsonPath("$.data", hasSize(3)))
			.andExpect(jsonPath("$.data[1].zone").value("Fès"))
			.andExpect(jsonPath("$.data[2].zone").value("Marrakech"))
			.andExpect(jsonPath("$.data[2].count").value(2));

		String id = read(mvc.perform(get("/api/public/landmarks?category=MOSQUE")), "$.data[0].id");
		mvc.perform(get("/api/public/landmarks/" + id))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.description").value("Sur l'océan Atlantique"))
			.andExpect(jsonPath("$.data.historicalPeriod").value("Médiévale"));
		mvc.perform(get("/api/public/landmarks/not-an-id")).andExpect(status().isNotFound());
	}

	@Test
	void adminsWriteAndAdminDataOnlyReads() throws Exception {
		String id = create(landmark("Jemaa el-Fna", "SQUARE", "Marrakech", 31.6258, -7.9891, 0, true, null));

		postAs(admin, "/api/admin/landmarks", landmark("jemaa EL-fna", "SQUARE", "marrakech", 31.6, -7.9, 0, false, null))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("LANDMARK_EXISTS"));
		postAs(admin, "/api/admin/landmarks", """
				{"name":"Bahia","zone":"Marrakech","latitude":95,"longitude":-7.98}""")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.category").exists())
			.andExpect(jsonPath("$.error.details.fields.latitude").exists());

		putAs(admin, "/api/admin/landmarks/" + id,
				landmark("Place Jemaa el-Fna", "SQUARE", "Marrakech", 31.6258, -7.9891, 35_000, true, "La place"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.name").value("Place Jemaa el-Fna"))
			.andExpect(jsonPath("$.data.priceCategory").value("HIGH"));
		String other = create(landmark("Koutoubia", "MOSQUE", "Marrakech", 31.6237, -7.9937, 0, true, null));
		putAs(admin, "/api/admin/landmarks/" + other,
				landmark("place jemaa el fna", "MOSQUE", "Marrakech", 31.6237, -7.9937, 0, true, null))
			.andExpect(status().isConflict());

		User data = user(Role.ADMIN_DATA);
		getAs(data, "/api/admin/landmarks").andExpect(status().isOk()).andExpect(jsonPath("$.meta.total").value(2));
		getAs(data, "/api/admin/landmarks/" + id).andExpect(status().isOk());
		postAs(data, "/api/admin/landmarks", landmark("Bahia", "PALACE", "Marrakech", 31.62, -7.98, 0, false, null))
			.andExpect(status().isForbidden());
		getAs(user(Role.CLIENT), "/api/admin/landmarks").andExpect(status().isForbidden());

		deleteAs(admin, "/api/admin/landmarks/" + id).andExpect(status().isOk());
		mvc.perform(get("/api/public/landmarks/" + id)).andExpect(status().isNotFound());
	}

	@Test
	void ofTwoSavesAtTheSameMomentOneWinsAndTheOtherIsAConflict() throws Exception {
		String id = create(landmark("Jemaa el-Fna", "SQUARE", "Marrakech", 31.6258, -7.9891, 0, true, null));
		String path = "/api/admin/landmarks/" + id;
		String one = landmark("Jemaa el-Fna", "SQUARE", "Marrakech", 31.6258, -7.9891, 0, true, "Un");
		String two = landmark("Jemaa el-Fna", "SQUARE", "Marrakech", 31.6258, -7.9891, 0, true, "Deux");
		List<ResultActions> answers = SimultaneousSaves.run(context, Landmark.class,
				List.of(() -> putAs(admin, path, one),
						() -> putAs(admin, path, two)));

		List<Integer> statuses = answers.stream().map(a -> a.andReturn().getResponse().getStatus()).toList();
		assertThat(statuses).containsExactlyInAnyOrder(200, 409);
		answers.get(statuses.indexOf(409)).andExpect(jsonPath("$.error.code").value("CONFLICT"));
		getAs(admin, path)
			.andExpect(jsonPath("$.data.description").value(statuses.indexOf(200) == 0 ? "Un" : "Deux"));
	}

	@Test
	void theCsvImportCreatesThenUpdatesByNameAndZone() throws Exception {
		importCsv(admin, HEADER
				+ "Jemaa el-Fna,square,Marrakech,31.6258,-7.9891,Gratuit,0,\"Conteurs, musiciens et \"\"halqa\"\"\",true\n"
				+ "Palais de la Bahia,Palace,Marrakech,31.6216,-7.9831,Payant,100,,false\n")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.rows").value(2))
			.andExpect(jsonPath("$.data.created").value(2))
			.andExpect(jsonPath("$.message").value("2 created, 0 updated, 0 unchanged"));
		mvc.perform(get("/api/public/landmarks?category=SQUARE"))
			.andExpect(jsonPath("$.data[0].description").value("Conteurs, musiciens et \"halqa\""))
			.andExpect(jsonPath("$.data[0].unesco").value(true));

		// Same file, the Bahia's fee changed, the names typed differently.
		importCsv(admin, HEADER
				+ "JEMAA EL-FNA,square,marrakech,31.6258,-7.9891,Gratuit,0,\"Conteurs, musiciens et \"\"halqa\"\"\",true\n"
				+ "Palais de la Bahia,Palace,Marrakech,31.6216,-7.9831,Payant,120.50,,false\n")
			.andExpect(jsonPath("$.data.created").value(0))
			.andExpect(jsonPath("$.data.updated").value(2))
			.andExpect(jsonPath("$.data.unchanged").value(0));
		importCsv(admin, HEADER + "JEMAA EL-FNA,square,marrakech,31.6258,-7.9891,Gratuit,0,"
				+ "\"Conteurs, musiciens et \"\"halqa\"\"\",true\n")
			.andExpect(jsonPath("$.data.unchanged").value(1));
		// A file without the optional columns keeps what they hold; an empty cell clears it.
		importCsv(admin, "name,category,zone,latitude,longitude\nJEMAA EL-FNA,square,marrakech,31.6258,-7.9891\n")
			.andExpect(jsonPath("$.data.unchanged").value(1));
		importCsv(admin, "name,category,zone,latitude,longitude,description\nJEMAA EL-FNA,square,marrakech,31.6258,-7.9891,\n")
			.andExpect(jsonPath("$.data.updated").value(1));
		mvc.perform(get("/api/public/landmarks?category=SQUARE"))
			.andExpect(jsonPath("$.data[0].description").doesNotExist())
			.andExpect(jsonPath("$.data[0].unesco").value(true));
		assertThat(mongo.getCollection(Collections.LANDMARKS).countDocuments()).isEqualTo(2);
		mvc.perform(get("/api/public/landmarks?category=PALACE"))
			.andExpect(jsonPath("$.data[0].entryFee").value(12_050))
			.andExpect(jsonPath("$.data[0].priceCategory").value("MEDIUM"));

		// A French-locale spreadsheet: BOM, semicolons, decimal commas, CRLF, a line break in quotes.
		importCsv(admin, "\uFEFFname;category;zone;latitude;longitude;entry_price_mad;description\r\n"
				+ "Tour Hassan;monument;Rabat;34,0240;-6,8227;0;\"Minaret inachevé\r\ndu XIIe siècle\"\r\n")
			.andExpect(jsonPath("$.data.created").value(1));
		mvc.perform(get("/api/public/landmarks?zone=rabat"))
			.andExpect(jsonPath("$.data[0].latitude").value(34.024))
			.andExpect(jsonPath("$.data[0].description").value("Minaret inachevé\r\ndu XIIe siècle"));
	}

	@Test
	void aWrongLineRefusesTheWholeFile() throws Exception {
		importCsv(admin, HEADER
				+ "Jemaa el-Fna,SQUARE,Marrakech,31.6258,-7.9891,,0,\"Deux\nlignes\",true\n"
				+ "Château,castle,Marrakech,31.6,-7.9,,0,,false\n"
				+ "Bahia,PALACE,Marrakech,abc,-7.9,,0,,false\n"
				+ "jemaa el fna,SQUARE,MARRAKECH,31.6258,-7.9891,,0,,true\n"
				+ ",MOSQUE,Rabat,34,-6,,0,,maybe\n")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("LANDMARK_IMPORT_INVALID"))
			.andExpect(jsonPath("$.error.details.errorCount").value(4))
			.andExpect(jsonPath("$.error.details.lines['4']").value(containsString("castle")))
			.andExpect(jsonPath("$.error.details.lines['5']").value(containsString("latitude")))
			.andExpect(jsonPath("$.error.details.lines['6']").value("Same name and zone as line 2"))
			.andExpect(jsonPath("$.error.details.lines['7']").value(containsString("unesco")));
		assertThat(mongo.getCollection(Collections.LANDMARKS).countDocuments()).isZero();

		importCsv(admin, "name,category,zone\nJemaa,SQUARE,Marrakech\n")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.lines['1']").value("Missing columns: latitude, longitude"));
		importCsv(admin, "").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.file").exists());
		importCsv(admin, HEADER).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("LANDMARK_IMPORT_INVALID"));
		importCsv(user(Role.ADMIN_DATA), HEADER + "Jemaa,SQUARE,Marrakech,31.6,-7.9,,0,,true\n")
			.andExpect(status().isForbidden());
	}
}
