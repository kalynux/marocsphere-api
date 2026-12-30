package ma.marocsphere.modules.passports;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.modules.bookings.BookingApiTest;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.services.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** The passport of an object: what is declared, what is verified, who may write it (D-215). */
class PassportTests extends BookingApiTest {

	static final String PUBLIC = "/api/public/passports";

	static final String STAFF = "/api/admin/passports";

	@Autowired
	UserService accounts;

	User admin;

	User support;

	final LocalDate told = LocalDate.now().minusDays(9);

	final LocalDate seen = LocalDate.now().minusDays(2);

	@BeforeEach
	void people() {
		admin = user(Role.ADMIN);
		support = user(Role.SUPPORT);
	}

	String passport(String material, LocalDate agreed) {
		return """
				{"name":"Bol bleu","uniquePiece":true,"words":"Je tourne depuis l'enfance.","nameAgreedOn":%s,"facts":[
				 {"kind":"MATERIAL","value":"%s","declaredOn":"%s","verifiedOn":"%s"},
				 {"kind":"MAKER","value":"Fatima Z.","declaredOn":"%s"}]}"""
			.formatted(agreed == null ? "null" : "\"" + agreed + "\"", material, told, seen, told);
	}

	String create(LocalDate agreed) throws Exception {
		return read(postAs(admin, STAFF, "{\"productId\":\"" + productId + "\",\"passport\":" + passport("Argile", agreed) + "}")
			.andExpect(status().isCreated()), "$.data.id");
	}

	@Test
	void theQrCodeOpensWhatIsKnown() throws Exception {
		String id = create(told);
		getAs(null, PUBLIC + "/1").andExpect(status().isNotFound());
		postAs(admin, STAFF + "/" + id + "/publish", null).andExpect(status().isOk());

		getAs(null, PUBLIC + "/1").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.facts[*].kind").value(contains("MAKER", "MATERIAL")))
			.andExpect(jsonPath("$.data.facts[0].verifiedOn").doesNotExist())
			.andExpect(jsonPath("$.data.facts[1].verifiedOn").value(seen.toString()))
			.andExpect(jsonPath("$.data.facts[1].verifiedBy").doesNotExist())
			.andExpect(jsonPath("$.data.artisan.name").doesNotExist())
			.andExpect(jsonPath("$.data.product.onSite").value(true));
		getAs(null, PUBLIC + "?productId=" + productId).andExpect(jsonPath("$.data[*].number").value(contains(1)));

		postAs(admin, STAFF + "/" + id + "/withdraw", null).andExpect(status().isOk());
		getAs(null, PUBLIC + "/1").andExpect(status().isNotFound());
		getAs(null, PUBLIC + "?productId=" + productId).andExpect(jsonPath("$.data").value(hasSize(0)));
	}

	@Test
	void eachObjectHasItsNumber() throws Exception {
		create(told);
		String second = create(told);
		getAs(support, STAFF + "/" + second).andExpect(jsonPath("$.data.number").value(2));
		getAs(support, STAFF + "?q=2").andExpect(jsonPath("$.data[*].id").value(contains(second)));
		getAs(support, STAFF + "?q=bol").andExpect(jsonPath("$.data").value(hasSize(2)));
		getAs(support, STAFF + "?published=true").andExpect(jsonPath("$.data").value(hasSize(0)));
	}

	@Test
	void nothingWithoutTheArtisansAgreement() throws Exception {
		String id = create(null);
		postAs(admin, STAFF + "/" + id + "/publish", null).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("PASSPORT_INCOMPLETE"));

		putAs(admin, STAFF + "/" + id, passport("Argile", told)).andExpect(status().isOk());
		postAs(admin, STAFF + "/" + id + "/publish", null).andExpect(status().isOk());
		putAs(admin, STAFF + "/" + id, passport("Argile", null)).andExpect(status().isConflict());
	}

	@Test
	void otherWordsAreNoLongerVerified() throws Exception {
		String id = create(told);
		putAs(support, STAFF + "/" + id, passport("Argile", told)).andExpect(status().isForbidden());
		putAs(admin, STAFF + "/" + id, passport("Argile", told))
			.andExpect(jsonPath("$.data.facts[1].verifiedBy").value(admin.getId()));
		putAs(admin, STAFF + "/" + id, passport("Porcelaine", told))
			.andExpect(jsonPath("$.data.facts[1].value").value("Porcelaine"))
			.andExpect(jsonPath("$.data.facts[1].verifiedOn").doesNotExist())
			.andExpect(jsonPath("$.data.facts[1].verifiedBy").doesNotExist());
	}

	@Test
	void noDayToCome() throws Exception {
		postAs(admin, STAFF, "{\"productId\":\"" + productId + "\",\"passport\":"
				+ passport("Argile", LocalDate.now().plusDays(2)) + "}")
			.andExpect(status().isBadRequest());
	}

	@Test
	void aClosedAccountLeavesNoName() throws Exception {
		String id = create(told);
		postAs(admin, STAFF + "/" + id + "/publish", null).andExpect(status().isOk());
		accounts.closeAndAnonymise(artisan.getId());
		getAs(null, PUBLIC + "/1").andExpect(status().isNotFound());
		getAs(admin, STAFF + "/" + id).andExpect(jsonPath("$.data.facts[*].kind").value(contains("MATERIAL")))
			.andExpect(jsonPath("$.data.words").doesNotExist());
	}
}
