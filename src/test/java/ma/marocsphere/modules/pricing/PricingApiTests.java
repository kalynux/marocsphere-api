package ma.marocsphere.modules.pricing;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.support.ApiTest;
import org.junit.jupiter.api.Test;

/** Admin price predictions with the fake provider (3.9, inventory #111–113). */
class PricingApiTests extends ApiTest {

	static final String RESTAURANT = "Meal, Inexpensive Restaurant";

	static String evolution(String params) {
		return "/api/admin/pricing/evolution?" + params;
	}

	@Test
	void bothAdminRolesReadTheOptionsAndAPeriodsPrices() throws Exception {
		User data = user(Role.ADMIN_DATA);
		getAs(data, "/api/admin/pricing/cities").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.length()").value(29))
			.andExpect(jsonPath("$.data[0]").value("Marrakech"));
		getAs(data, "/api/admin/pricing/categories")
			.andExpect(jsonPath("$.data[0].name").value("Restauration"))
			.andExpect(jsonPath("$.data[0].items[0]").value(RESTAURANT));
		getAs(user(Role.ADMIN), "/api/admin/pricing/tiers").andExpect(jsonPath("$.data[1]").value("Luxury"));

		getAs(data, evolution("city=Marrakech&category=Restauration&item=" + RESTAURANT
				+ "&tier=Luxury&from=2027-01&to=2027-12&referencePrice=15000"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.city").value("Marrakech"))
			.andExpect(jsonPath("$.data.tier").value("Luxury"))
			.andExpect(jsonPath("$.data.referencePrice").value(15000))
			.andExpect(jsonPath("$.data.currency").value("MAD"))
			.andExpect(jsonPath("$.data.months.length()").value(12))
			.andExpect(jsonPath("$.data.months[0].month").value("2027-01"))
			.andExpect(jsonPath("$.data.months[11].month").value("2027-12"))
			.andExpect(jsonPath("$.data.months[0].price").isNumber())
			.andExpect(jsonPath("$.data.months[0].confidence").value(0.5));
		// Defaults: Standard, 120 MAD.
		getAs(data, evolution("city=Fès&category=Shopping&item=Local Crafts&from=2027-03&to=2027-03"))
			.andExpect(jsonPath("$.data.tier").value("Standard"))
			.andExpect(jsonPath("$.data.referencePrice").value(12000))
			.andExpect(jsonPath("$.data.months.length()").value(1));
	}

	@Test
	void theQueryIsChecked() throws Exception {
		User admin = user(Role.ADMIN);
		String ok = "category=Restauration&item=" + RESTAURANT;
		getAs(admin, evolution("city=Paris&" + ok + "&from=2027-01&to=2027-02"))
			.andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.details.fields.city").exists());
		getAs(admin, evolution("city=Rabat&category=Restauration&item=Taxi Start&from=2027-01&to=2027-02"))
			.andExpect(jsonPath("$.error.details.fields.item").exists());
		getAs(admin, evolution("city=Rabat&category=Food&item=x&from=2027-01&to=2027-02"))
			.andExpect(jsonPath("$.error.details.fields.category").exists());
		getAs(admin, evolution("city=Rabat&" + ok + "&tier=Budget&from=2027-01&to=2027-02"))
			.andExpect(jsonPath("$.error.details.fields.tier").exists());
		getAs(admin, evolution("city=Rabat&" + ok + "&from=2027-05&to=2027-02"))
			.andExpect(jsonPath("$.error.details.fields.to").exists());
		getAs(admin, evolution("city=Rabat&" + ok + "&from=2027-01&to=2030-01"))
			.andExpect(jsonPath("$.error.details.fields.to").value("At most 36 months"));
		getAs(admin, evolution("city=Rabat&" + ok + "&from=2027-01-01&to=2027-02"))
			.andExpect(jsonPath("$.error.details.fields.from").exists());
		getAs(admin, evolution("city=Rabat&" + ok + "&to=2027-02"))
			.andExpect(jsonPath("$.error.details.fields.from").exists());
		getAs(admin, evolution("city=Rabat&" + ok + "&from=2027-01&to=2027-02&referencePrice=0"))
			.andExpect(jsonPath("$.error.details.fields.referencePrice").exists());

		getAs(user(Role.CLIENT), "/api/admin/pricing/cities").andExpect(status().isForbidden());
		getAs(user(Role.SUPPORT), "/api/admin/pricing/cities").andExpect(status().isForbidden());
		getAs(null, "/api/admin/pricing/cities").andExpect(status().isUnauthorized());
	}
}
