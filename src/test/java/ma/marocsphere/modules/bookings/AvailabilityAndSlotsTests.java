package ma.marocsphere.modules.bookings;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.common.PublicationStatus;
import ma.marocsphere.modules.artisans.models.Artisan;
import ma.marocsphere.modules.artisans.models.Craft;
import ma.marocsphere.modules.catalog.models.Product;
import ma.marocsphere.modules.users.models.User;
import org.junit.jupiter.api.Test;

/** Setting availability, and the public slots computed from it (3.5). */
class AvailabilityAndSlotsTests extends BookingApiTest {

	@Test
	void theProviderReadsAndReplacesTheirWeek() throws Exception {
		getAs(guide, "/api/guide/private-tour/availability").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.offeringType").value("GUIDE"))
			.andExpect(jsonPath("$.data.offeringId").value(guideId))
			.andExpect(jsonPath("$.data.timezone").value("Africa/Casablanca"))
			.andExpect(jsonPath("$.data.weekly", hasSize(7)));

		String yesterday = LocalDate.now().minusDays(2).toString();
		putAs(guide, "/api/guide/private-tour/availability", """
				{"weekly":[{"dayOfWeek":6,"start":"14:00","end":"18:00"},{"dayOfWeek":1,"start":"08:00","end":"12:00"}],
				 "blockedDates":["%s","%s","%s"]}""".formatted(day, yesterday, day))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.weekly[0].dayOfWeek").value(1))
			.andExpect(jsonPath("$.data.weekly[1].dayOfWeek").value(6))
			.andExpect(jsonPath("$.data.blockedDates", contains(day.toString())));
	}

	@Test
	void aWeekWithMistakesIsRefusedWithEachOne() throws Exception {
		putAs(artisan, "/api/artisan/products/" + productId + "/availability", """
				{"weekly":[{"dayOfWeek":1,"start":"09:00","end":"13:00"},{"dayOfWeek":1,"start":"12:00","end":"16:00"},
				           {"dayOfWeek":2,"start":"10:00","end":"09:00"},{"dayOfWeek":3,"start":"09:00","end":"10:00"}]}""")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"))
			.andExpect(jsonPath("$.error.details.fields['weekly[1]']").exists())
			.andExpect(jsonPath("$.error.details.fields['weekly[2].end']").exists())
			.andExpect(jsonPath("$.error.details.fields['weekly[3].end']").value("The window is shorter than one session (120 min)"));

		putAs(artisan, "/api/artisan/products/" + productId + "/availability", """
				{"weekly":[{"dayOfWeek":7,"start":"9:00","end":"10:10"}]}""")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields['weekly[0].dayOfWeek']").exists())
			.andExpect(jsonPath("$.error.details.fields['weekly[0].start']").exists())
			.andExpect(jsonPath("$.error.details.fields['weekly[0].end']").exists());
		putAs(artisan, "/api/artisan/products/" + productId + "/availability", "{}")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.weekly").exists());
	}

	@Test
	void onlyTheOwnerSetsAnOfferingsAvailability() throws Exception {
		User other = user(Role.ARTISAN);
		artisans.save(new Artisan(other.getId(), Craft.CARPETS, "Taznakht", null, false));
		getAs(other, "/api/artisan/products/" + productId + "/availability").andExpect(status().isNotFound());
		putAs(other, "/api/artisan/products/" + productId + "/availability", week("09:00", "11:00"))
			.andExpect(status().isNotFound());
		getAs(client, "/api/guide/private-tour/availability").andExpect(status().isForbidden());
	}

	@Test
	void slotsListEachSessionWithItsSeats() throws Exception {
		getAs(null, "/api/public/offerings/Workshop/" + productId + "/slots?from=" + day + "&to=" + day.plusDays(1))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.title").value("Tajine workshop"))
			.andExpect(jsonPath("$.data.unit").value("PERSON"))
			.andExpect(jsonPath("$.data.unitPrice").value(20_000))
			.andExpect(jsonPath("$.data.capacity").value(4))
			.andExpect(jsonPath("$.data.slots", hasSize(8)))
			.andExpect(jsonPath("$.data.slots[0].startAt").value(at("09:00")))
			.andExpect(jsonPath("$.data.slots[0].endAt").value(at("11:00")))
			.andExpect(jsonPath("$.data.slots[0].seatsLeft").value(4))
			.andExpect(jsonPath("$.data.ranges", hasSize(0)));

		getAs(null, "/api/public/offerings/guide/" + guideId + "/slots?from=" + day + "&to=" + day)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.unit").value("HOUR"))
			.andExpect(jsonPath("$.data.minHours").value(2))
			.andExpect(jsonPath("$.data.slots", hasSize(0)))
			.andExpect(jsonPath("$.data.ranges", hasSize(1)))
			.andExpect(jsonPath("$.data.ranges[0].startAt").value(at("08:00")))
			.andExpect(jsonPath("$.data.ranges[0].endAt").value(at("18:00")));
	}

	@Test
	void slotsAnswerOnlyForSomethingBookable() throws Exception {
		getAs(null, "/api/public/offerings/product/" + productId + "/slots").andExpect(status().isNotFound());
		getAs(null, "/api/public/offerings/workshop/" + productId + "/slots?from=" + day + "&to=" + day.plusDays(31))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.to").exists());
		getAs(null, "/api/public/offerings/workshop/" + productId + "/slots?from=" + day + "&to=" + day.minusDays(1))
			.andExpect(status().isBadRequest());

		Product product = products.findById(productId).orElseThrow();
		product.setWorkshop(null);
		products.save(product);
		getAs(null, "/api/public/offerings/workshop/" + productId + "/slots").andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("BOOKING_NOT_BOOKABLE"));
		product = products.findById(productId).orElseThrow();
		product.setStatus(PublicationStatus.UNPUBLISHED);
		products.save(product);
		getAs(null, "/api/public/offerings/workshop/" + productId + "/slots").andExpect(status().isNotFound());
	}

	@Test
	void anEmptyWeekClosesBookings() throws Exception {
		putAs(guide, "/api/guide/experiences/" + experienceId + "/availability", "{\"weekly\":[]}")
			.andExpect(status().isOk());
		getAs(null, "/api/public/offerings/experience/" + experienceId + "/slots").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.slots", hasSize(0)));
		book(client, "EXPERIENCE", experienceId, at("09:00"), 1, null).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("BOOKING_SLOT_UNAVAILABLE"));
	}
}
