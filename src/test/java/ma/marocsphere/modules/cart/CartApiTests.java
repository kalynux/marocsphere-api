package ma.marocsphere.modules.cart;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.common.PublicationStatus;
import ma.marocsphere.modules.artisans.models.Artisan;
import ma.marocsphere.modules.artisans.models.Craft;
import ma.marocsphere.modules.artisans.repositories.ArtisanRepository;
import ma.marocsphere.modules.cart.models.Cart;
import ma.marocsphere.modules.cart.models.CartLine;
import ma.marocsphere.modules.cart.repositories.CartRepository;
import ma.marocsphere.modules.catalog.models.Product;
import ma.marocsphere.modules.catalog.models.SaleOption;
import ma.marocsphere.modules.catalog.models.WorkshopOption;
import ma.marocsphere.modules.catalog.repositories.ProductRepository;
import ma.marocsphere.modules.clients.models.Client;
import ma.marocsphere.modules.clients.repositories.ClientRepository;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.support.ApiTest;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** {@code /api/client/cart} (3.11, ADR-002 D-4, D-66). */
class CartApiTests extends ApiTest {

	static final String CART = "/api/client/cart";

	@Autowired
	ArtisanRepository artisans;

	@Autowired
	ProductRepository products;

	@Autowired
	ClientRepository clients;

	@Autowired
	CartRepository carts;

	User client;

	String artisan1;

	String artisan2;

	String tajine;

	String bag;

	String draft;

	String workshopOnly;

	String soldOut;

	@BeforeEach
	void aShop() {
		artisan1 = artisans.save(new Artisan(user(Role.ARTISAN).getId(), Craft.POTTERY, "Safi", null, false)).getId();
		artisan2 = artisans.save(new Artisan(user(Role.ARTISAN).getId(), Craft.LEATHERWORK, "Fès", null, false)).getId();
		tajine = product(artisan1, "Tajine", PublicationStatus.PUBLISHED, sale(35_000, 5));
		bag = product(artisan2, "Bag", PublicationStatus.PUBLISHED, sale(120_000, 1));
		draft = product(artisan1, "Draft", PublicationStatus.DRAFT, sale(10_000, 3));
		workshopOnly = product(artisan1, "Workshop", PublicationStatus.PUBLISHED, null);
		soldOut = product(artisan2, "Babouches", PublicationStatus.PUBLISHED, sale(45_000, 0));
		client = user(Role.CLIENT);
		clients.save(new Client(client.getId()));
	}

	String product(String artisanId, String name, PublicationStatus status, SaleOption sale) {
		Product p = new Product(artisanId);
		p.setName(name);
		p.setStatus(status);
		p.setSale(sale);
		if (sale == null) {
			p.setWorkshop(new WorkshopOption(true, 20_000L, "MAD", 120, 4, 24, "Turn a bowl", null));
		}
		return products.save(p).getId();
	}

	static SaleOption sale(long price, int stock) {
		return new SaleOption(true, price, "MAD", stock, 1_000, 20, 20, 10, null);
	}

	static String qty(int n) {
		return "{\"quantity\":" + n + "}";
	}

	void setSale(String productId, SaleOption sale) {
		Product p = products.findById(productId).orElseThrow();
		p.setSale(sale);
		products.save(p);
	}

	@Test
	void anEmptyCartBeforeTheFirstItem() throws Exception {
		getAs(client, CART).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.groups", hasSize(0)))
			.andExpect(jsonPath("$.data.lineCount").value(0))
			.andExpect(jsonPath("$.data.itemsSubtotal").value(0))
			.andExpect(jsonPath("$.data.currency").value("MAD"))
			.andExpect(jsonPath("$.data.readyForCheckout").value(false))
			.andExpect(jsonPath("$.data.updatedAt").doesNotExist());
		assertThat(carts.count()).as("reading makes no cart").isZero();
	}

	@Test
	void groupsPerArtisanAndSetsQuantities() throws Exception {
		putAs(client, CART + "/items/" + tajine, qty(2)).andExpect(status().isOk());
		putAs(client, CART + "/items/" + bag, qty(1)).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.groups", hasSize(2)))
			.andExpect(jsonPath("$.data.groups[0].artisan.id").value(artisan1))
			.andExpect(jsonPath("$.data.groups[0].subtotal").value(70_000))
			.andExpect(jsonPath("$.data.groups[0].lines[0].name").value("Tajine"))
			.andExpect(jsonPath("$.data.groups[0].lines[0].unitPrice").value(35_000))
			.andExpect(jsonPath("$.data.groups[0].lines[0].lineTotal").value(70_000))
			.andExpect(jsonPath("$.data.groups[0].lines[0].stock").value(5))
			.andExpect(jsonPath("$.data.groups[0].lines[0].status").value("AVAILABLE"))
			.andExpect(jsonPath("$.data.groups[1].artisan.id").value(artisan2))
			.andExpect(jsonPath("$.data.itemsSubtotal").value(190_000))
			.andExpect(jsonPath("$.data.itemCount").value(3))
			.andExpect(jsonPath("$.data.lineCount").value(2))
			.andExpect(jsonPath("$.data.shippingFee").doesNotExist())
			.andExpect(jsonPath("$.data.readyForCheckout").value(true));

		putAs(client, CART + "/items/" + tajine, qty(3)).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.groups[0].lines[0].quantity").value(3))
			.andExpect(jsonPath("$.data.groups[0].subtotal").value(105_000));
		assertThat(carts.count()).isEqualTo(1);
	}

	@Test
	void refusesWhatCannotBeBought() throws Exception {
		putAs(client, CART + "/items/" + draft, qty(1)).andExpect(status().isNotFound());
		putAs(client, CART + "/items/not-an-id", qty(1)).andExpect(status().isNotFound());
		putAs(client, CART + "/items/" + new ObjectId(), qty(1)).andExpect(status().isNotFound());
		putAs(client, CART + "/items/" + workshopOnly, qty(1)).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("CART_PRODUCT_NOT_FOR_SALE"));
		putAs(client, CART + "/items/" + soldOut, qty(1)).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("CART_NOT_ENOUGH_STOCK"))
			.andExpect(jsonPath("$.error.details.stock").value(0));
		putAs(client, CART + "/items/" + tajine, qty(6)).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.details.stock").value(5))
			.andExpect(jsonPath("$.error.details.productId").value(tajine));
		putAs(client, CART + "/items/" + tajine, qty(0)).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.quantity").exists());
		putAs(client, CART + "/items/" + tajine, qty(100)).andExpect(status().isBadRequest());
		putAs(client, CART + "/items/" + tajine, "{}").andExpect(status().isBadRequest());
		assertThat(carts.count()).isZero();
	}

	@Test
	void flagsLinesThatChangedAndReadsPricesLive() throws Exception {
		putAs(client, CART + "/items/" + tajine, qty(3)).andExpect(status().isOk());
		putAs(client, CART + "/items/" + bag, qty(1)).andExpect(status().isOk());

		setSale(tajine, sale(40_000, 2));
		Product b = products.findById(bag).orElseThrow();
		b.setStatus(PublicationStatus.UNPUBLISHED);
		products.save(b);

		getAs(client, CART).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.groups[0].lines[0].status").value("NOT_ENOUGH_STOCK"))
			.andExpect(jsonPath("$.data.groups[0].lines[0].unitPrice").value(40_000))
			.andExpect(jsonPath("$.data.groups[0].lines[0].stock").value(2))
			.andExpect(jsonPath("$.data.groups[0].lines[0].lineTotal").doesNotExist())
			.andExpect(jsonPath("$.data.groups[1].lines[0].status").value("UNAVAILABLE"))
			.andExpect(jsonPath("$.data.groups[1].lines[0].name").value("Bag"))
			.andExpect(jsonPath("$.data.groups[1].lines[0].unitPrice").doesNotExist())
			.andExpect(jsonPath("$.data.itemsSubtotal").value(0))
			.andExpect(jsonPath("$.data.readyForCheckout").value(false));

		putAs(client, CART + "/items/" + tajine, qty(2)).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.groups[0].lines[0].status").value("AVAILABLE"))
			.andExpect(jsonPath("$.data.itemsSubtotal").value(80_000));
		// an unavailable line cannot be changed, only removed
		putAs(client, CART + "/items/" + bag, qty(1)).andExpect(status().isNotFound());
		deleteAs(client, CART + "/items/" + bag).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.groups", hasSize(1)))
			.andExpect(jsonPath("$.data.readyForCheckout").value(true));

		setSale(tajine, sale(40_000, 0));
		getAs(client, CART).andExpect(jsonPath("$.data.groups[0].lines[0].status").value("OUT_OF_STOCK"));
	}

	@Test
	void removingAndEmptying() throws Exception {
		deleteAs(client, CART + "/items/" + tajine).andExpect(status().isOk());
		deleteAs(client, CART).andExpect(status().isOk());
		assertThat(carts.count()).as("nothing to remove: no cart made").isZero();

		putAs(client, CART + "/items/" + tajine, qty(1)).andExpect(status().isOk());
		putAs(client, CART + "/items/" + bag, qty(1)).andExpect(status().isOk());
		deleteAs(client, CART + "/items/" + new ObjectId()).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.lineCount").value(2));
		deleteAs(client, CART).andExpect(status().isOk())
			.andExpect(jsonPath("$.message").value("Cart emptied"))
			.andExpect(jsonPath("$.data.lineCount").value(0))
			.andExpect(jsonPath("$.data.updatedAt").exists());
	}

	@Test
	void atMostFiftyProducts() throws Exception {
		String clientId = clients.findByUserId(client.getId()).orElseThrow().getId();
		Cart full = new Cart(clientId);
		List<CartLine> lines = new ArrayList<>();
		for (int i = 0; i < 50; i++) {
			lines.add(new CartLine(new ObjectId().toHexString(), artisan1, 1, Instant.now()));
		}
		full.setLines(lines);
		carts.save(full);

		putAs(client, CART + "/items/" + tajine, qty(1)).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("CART_LINE_LIMIT_REACHED"));
		getAs(client, CART).andExpect(jsonPath("$.data.lineCount").value(50))
			.andExpect(jsonPath("$.data.groups[0].lines[0].status").value("UNAVAILABLE"));
		postAs(client, CART + "/merge", "{\"items\":[{\"productId\":\"" + tajine + "\",\"quantity\":1}]}")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.adjustments[0].reason").value("LINE_LIMIT_REACHED"));
	}

	@Test
	void mergesTheVisitorsCart() throws Exception {
		putAs(client, CART + "/items/" + tajine, qty(2)).andExpect(status().isOk());
		String unknown = new ObjectId().toHexString();
		String body = """
				{"items":[
				 {"productId":"%s","quantity":4},
				 {"productId":"%s","quantity":1},
				 {"productId":"%s","quantity":1},
				 {"productId":"%s","quantity":1},
				 {"productId":"%s","quantity":1},
				 {"productId":"%s","quantity":1}]}""".formatted(tajine, bag, bag, draft, soldOut, unknown);
		postAs(client, CART + "/merge", body).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.cart.groups", hasSize(2)))
			.andExpect(jsonPath("$.data.cart.groups[0].lines[0].quantity").value(5))
			.andExpect(jsonPath("$.data.cart.groups[1].lines[0].quantity").value(1))
			.andExpect(jsonPath("$.data.cart.readyForCheckout").value(true))
			.andExpect(jsonPath("$.data.adjustments", hasSize(5)))
			.andExpect(jsonPath("$.data.adjustments[0].productId").value(tajine))
			.andExpect(jsonPath("$.data.adjustments[0].reason").value("QUANTITY_REDUCED"))
			.andExpect(jsonPath("$.data.adjustments[0].quantity").value(5))
			.andExpect(jsonPath("$.data.adjustments[1].reason").value("QUANTITY_REDUCED"))
			.andExpect(jsonPath("$.data.adjustments[2].reason").value("PRODUCT_UNAVAILABLE"))
			.andExpect(jsonPath("$.data.adjustments[3].reason").value("OUT_OF_STOCK"))
			.andExpect(jsonPath("$.data.adjustments[4].productId").value(unknown));

		postAs(client, CART + "/merge", "{\"items\":[]}").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.cart.lineCount").value(2))
			.andExpect(jsonPath("$.data.adjustments", hasSize(0)));
		postAs(client, CART + "/merge", "{\"items\":[{\"productId\":\"" + tajine + "\",\"quantity\":0}]}")
			.andExpect(status().isBadRequest());
		postAs(client, CART + "/merge", "{}").andExpect(status().isBadRequest());
	}

	@Test
	void onlyClients() throws Exception {
		getAs(user(Role.ARTISAN), CART).andExpect(status().isForbidden());
		getAs(user(Role.ADMIN), CART).andExpect(status().isForbidden());
		getAs(null, CART).andExpect(status().isUnauthorized());
	}

	@Test
	void eachClientHasTheirOwnCart() throws Exception {
		putAs(client, CART + "/items/" + tajine, qty(2)).andExpect(status().isOk());
		User other = user(Role.CLIENT);
		clients.save(new Client(other.getId()));
		getAs(other, CART).andExpect(jsonPath("$.data.lineCount").value(0));
		putAs(other, CART + "/items/" + tajine, qty(1)).andExpect(status().isOk());
		getAs(client, CART).andExpect(jsonPath("$.data.groups[0].lines[0].quantity").value(2));
	}

	@Test
	void closingTheAccountDeletesTheCart() throws Exception {
		putAs(client, CART + "/items/" + tajine, qty(2)).andExpect(status().isOk());
		String clientId = clients.findByUserId(client.getId()).orElseThrow().getId();
		deleteAs(user(Role.ADMIN), "/api/admin/clients/" + clientId).andExpect(status().isOk());
		assertThat(carts.count()).isZero();
	}
}
