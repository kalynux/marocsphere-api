package ma.marocsphere.modules.experiences;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Path;
import java.util.List;

import ma.marocsphere.config.StorageProperties;
import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.images.GalleryImage;
import ma.marocsphere.modules.experiences.repositories.ExperienceRepository;
import ma.marocsphere.modules.guides.models.CertificationStatus;
import ma.marocsphere.modules.guides.models.Guide;
import ma.marocsphere.modules.guides.repositories.GuideRepository;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.support.ApiTest;
import ma.marocsphere.support.Pictures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;

/**
 * {@code /api/guide/experiences/{id}/images} (3.4, inventory #66–#69). The rules themselves are
 * shared with products ({@code ImageGallery}) and tested in depth there; this covers the routes,
 * the folder, the limit code and the public view.
 */
class ExperienceImageTests extends ApiTest {

	static final byte[] PNG = Pictures.png(60, 40);

	@Autowired
	GuideRepository guides;

	@Autowired
	ExperienceRepository experiences;

	@Autowired
	StorageProperties storage;

	User guide;

	String experienceId;

	@BeforeEach
	void anExperience() throws Exception {
		guide = user(Role.GUIDE);
		Guide g = new Guide(guide.getId(), "Marrakech", List.of("fr"));
		g.setCertificationStatus(CertificationStatus.CERTIFIED);
		g.setAvailable(true);
		guides.save(g);
		experienceId = read(postAs(guide, "/api/guide/experiences", """
				{"title":"Médina walk","category":"CULTURAL","city":"Marrakech","meetingPoint":"Jemaa el-Fna",
				 "durationMinutes":120,"maxParticipants":8,"pricePerPerson":30000}""").andExpect(status().isCreated()),
				"$.data.id");
	}

	String images() {
		return "/api/guide/experiences/" + experienceId + "/images";
	}

	ResultActions upload(User as, String path) throws Exception {
		return call(multipart(path).file(new MockMultipartFile("file", "a.png", "image/png", PNG)), as);
	}

	String add() throws Exception {
		return read(upload(guide, images()).andExpect(status().isCreated()), "$.data.id");
	}

	List<GalleryImage> stored() {
		return experiences.findById(experienceId).orElseThrow().getImages();
	}

	Path fileOf(String key) {
		return Path.of(storage.localDir()).resolve(key);
	}

	@Test
	void imagesAreStoredUnderTheExperienceAndShownPublicly() throws Exception {
		upload(guide, images()).andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.cover").value(true))
			.andExpect(jsonPath("$.data.url", startsWith(storage.base() + "/experiences/" + experienceId + "/")));
		String second = add();
		GalleryImage first = stored().getFirst();
		assertThat(first.key()).startsWith("experiences/" + experienceId + "/").endsWith(".webp");
		assertThat(fileOf(first.key())).exists();

		call(multipart(HttpMethod.PUT, images() + "/" + second).file(new MockMultipartFile("file", "b.png", "image/png", PNG)),
				guide).andExpect(status().isOk()).andExpect(jsonPath("$.data.id").value(second));
		putAs(guide, images() + "/" + second + "/cover", null).andExpect(status().isOk())
			.andExpect(jsonPath("$.data[1].cover").value(true));
		putAs(guide, images() + "/order", "{\"imageIds\":[\"" + second + "\",\"" + first.id() + "\"]}")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data[*].id", contains(second, first.id())));

		postAs(guide, "/api/guide/experiences/" + experienceId + "/publish", null).andExpect(status().isOk());
		getAs(null, "/api/public/experiences/" + experienceId)
			.andExpect(jsonPath("$.data.images", hasSize(2)))
			.andExpect(jsonPath("$.data.coverUrl", startsWith(storage.base() + "/experiences/")));
		getAs(null, "/api/public/experiences").andExpect(jsonPath("$.data[0].coverUrl").exists())
			.andExpect(jsonPath("$.data[0].coverSizes.card.width").value(60));
		getAs(guide, "/api/guide/experiences").andExpect(jsonPath("$.data[0].coverSizes.card.height").value(40));

		deleteAs(guide, images() + "/" + first.id()).andExpect(status().isOk());
		assertThat(fileOf(first.key())).doesNotExist();
		assertThat(fileOf(first.photo().original())).doesNotExist();
		String last = stored().getFirst().key();
		deleteAs(guide, "/api/guide/experiences/" + experienceId).andExpect(status().isOk());
		assertThat(fileOf(last)).doesNotExist();
	}

	@Test
	void theOriginalsAddressIsGivenToNobody() throws Exception {
		add();
		postAs(guide, "/api/guide/experiences/" + experienceId + "/publish", null).andExpect(status().isOk());
		String original = stored().getFirst().photo().original();
		String name = original.substring(original.lastIndexOf('/') + 1, original.lastIndexOf('.'));
		User staff = user(Role.SUPER_ADMIN);
		for (ResultActions answer : List.of(getAs(guide, images()), getAs(guide, "/api/guide/experiences"),
				getAs(guide, "/api/guide/experiences/" + experienceId), getAs(null, "/api/public/experiences"),
				getAs(null, "/api/public/experiences/" + experienceId), getAs(staff, "/api/admin/experiences"),
				getAs(staff, "/api/admin/experiences/" + experienceId))) {
			assertThat(answer.andExpect(status().isOk()).andReturn().getResponse().getContentAsString())
				.contains(storage.base()).doesNotContain(name).doesNotContain("originals");
		}
	}

	@Test
	void atMostTenImages() throws Exception {
		for (int i = 0; i < 10; i++) {
			add();
		}
		upload(guide, images()).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("EXPERIENCE_IMAGE_LIMIT_REACHED"));
		assertThat(stored()).hasSize(10);
	}

	@Test
	void onlyTheGuideTouchesTheirImages() throws Exception {
		String id = add();
		User other = user(Role.GUIDE);
		guides.save(new Guide(other.getId(), "Fès", List.of("fr")));
		getAs(other, images()).andExpect(status().isNotFound());
		upload(other, images()).andExpect(status().isNotFound());
		deleteAs(other, images() + "/" + id).andExpect(status().isNotFound());
		upload(user(Role.ARTISAN), images()).andExpect(status().isForbidden());
		upload(null, images()).andExpect(status().isUnauthorized());
		getAs(guide, images()).andExpect(jsonPath("$.data", hasSize(1)));
		deleteAs(guide, images() + "/nope").andExpect(status().isNotFound());
	}
}
