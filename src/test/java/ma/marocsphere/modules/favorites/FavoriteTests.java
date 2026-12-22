package ma.marocsphere.modules.favorites;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.database.Collections;
import ma.marocsphere.modules.bookings.BookingApiTest;
import ma.marocsphere.modules.catalog.models.Product;
import ma.marocsphere.modules.favorites.services.FavoriteService;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.services.UserService;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.test.web.servlet.ResultActions;

/** A client's favorites (3.6). */
class FavoriteTests extends BookingApiTest {

	@Autowired
	UserService userService;

	ResultActions add(User as, String type, String id) throws Exception {
		return postAs(as, "/api/client/favorites", "{\"itemType\":\"%s\",\"itemId\":\"%s\"}".formatted(type, id));
	}

	String artisanId() {
		return artisans.findByUserId(artisan.getId()).orElseThrow().getId();
	}

	@Test
	void addingIsIdempotentAndTheListShowsTheMarketplaceCard() throws Exception {
		add(client, "PRODUCT", productId).andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.available").value(true))
			.andExpect(jsonPath("$.data.item.name").value("Tajine workshop"));
		add(client, "PRODUCT", productId).andExpect(status().isOk());
		add(client, "EXPERIENCE", experienceId).andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.item.title").value("Médina walk"));
		add(client, "GUIDE", guideId).andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.item.city").value("Marrakech"));
		add(client, "ARTISAN", artisanId()).andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.item.city").value("Safi"));

		getAs(client, "/api/client/favorites").andExpect(status().isOk())
			.andExpect(jsonPath("$.data", hasSize(4)))
			.andExpect(jsonPath("$.meta.total").value(4));
		getAs(client, "/api/client/favorites?itemType=PRODUCT").andExpect(jsonPath("$.data", hasSize(1)));
		getAs(client, "/api/client/favorites/ids?itemType=PRODUCT").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.itemIds", contains(productId)));
		getAs(client(), "/api/client/favorites").andExpect(jsonPath("$.data", hasSize(0)));
	}

	@Test
	void aFavoriteThatLeftTheMarketplaceStaysAsUnavailable() throws Exception {
		add(client, "PRODUCT", productId).andExpect(status().isCreated());
		mongo.updateFirst(Query.query(Criteria.where("_id").is(productId)), Update.update("status", "DRAFT"),
				Product.class);
		getAs(client, "/api/client/favorites").andExpect(jsonPath("$.data[0].available").value(false))
			.andExpect(jsonPath("$.data[0].item").value(nullValue()));
		// …but it cannot be added while off the marketplace.
		add(client(), "PRODUCT", productId).andExpect(status().isNotFound());
		add(client, "EXPERIENCE", new ObjectId().toHexString()).andExpect(status().isNotFound());
		add(client, "EXPERIENCE", "nope").andExpect(status().isNotFound());
		add(client, "SHOP", productId).andExpect(status().isBadRequest());
	}

	@Test
	void removingIsIdempotent() throws Exception {
		add(client, "GUIDE", guideId).andExpect(status().isCreated());
		deleteAs(client, "/api/client/favorites/GUIDE/" + guideId).andExpect(status().isOk());
		deleteAs(client, "/api/client/favorites/GUIDE/" + guideId).andExpect(status().isOk());
		getAs(client, "/api/client/favorites").andExpect(jsonPath("$.data", hasSize(0)));
	}

	@Test
	void aClientKeepsAtMost500() throws Exception {
		String clientId = clients.findByUserId(client.getId()).orElseThrow().getId();
		List<Document> many = new ArrayList<>();
		for (int i = 0; i < FavoriteService.MAX_FAVORITES; i++) {
			many.add(new Document("clientId", new ObjectId(clientId)).append("itemType", "PRODUCT")
				.append("itemId", new ObjectId()));
		}
		mongo.getCollection(Collections.FAVORITES).insertMany(many);
		add(client, "GUIDE", guideId).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("FAVORITE_LIMIT_REACHED"));
	}

	@Test
	void onlyClientsHaveFavoritesAndClosingTheAccountDeletesThem() throws Exception {
		add(user(Role.GUIDE), "PRODUCT", productId).andExpect(status().isForbidden());
		add(client, "PRODUCT", productId).andExpect(status().isCreated());
		userService.closeAndAnonymise(client.getId());
		assertThat(mongo.getCollection(Collections.FAVORITES).countDocuments()).isZero();
	}
}
