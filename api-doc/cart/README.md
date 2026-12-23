# Cart

Step 3.11 (ADR-002 D-4, D-22, D-66). Source: `modules/cart/`. Shared rules (envelope, errors,
roles): [../README.md](../README.md).

A client's cart holds products **for sale online** from **any number of artisans**. At checkout
it is split into **one order per artisan**, each shipped as its own parcel. The cart already
shows that split: its lines come **grouped per artisan**.

Checkout (a shipping quote per artisan for one address, then one payment) is in
[orders](../orders/README.md) (3.13). A paid checkout takes its products out of the cart.

| Endpoint | Who | What |
|---|---|---|
| `GET /api/client/cart` | CLIENT | The cart |
| `PUT /api/client/cart/items/{productId}` | CLIENT | Add a product, or set its quantity: `{ "quantity": 2 }` |
| `DELETE /api/client/cart/items/{productId}` | CLIENT | Remove a product |
| `DELETE /api/client/cart` | CLIENT | Empty the cart |
| `POST /api/client/cart/merge` | CLIENT | Hand over the visitor's cart, once, right after sign-in |

Every call answers the **whole cart**, so the page can simply redraw it.

## The cart

```json
{
  "groups": [
    {
      "artisan": { "id": "…", "firstName": "Fatima", "lastName": "Zahra", "city": "Safi",
                   "cooperativeName": "Coopérative Poterie de Safi" },
      "lines": [
        { "productId": "…", "name": "Tajine émaillé de Safi", "coverUrl": "https://…",
          "unitPrice": 35000, "currency": "MAD", "quantity": 2, "lineTotal": 70000,
          "stock": 12, "status": "AVAILABLE", "addedAt": "2026-12-20T18:00:00Z" }
      ],
      "subtotal": 70000
    },
    {
      "artisan": { "id": "…", "firstName": "Youssef", "lastName": "Benali", "city": "Fès", "cooperativeName": null },
      "lines": [
        { "productId": "…", "name": "Babouches brodées", "coverUrl": null, "unitPrice": 45000,
          "currency": "MAD", "quantity": 1, "lineTotal": null, "stock": 0,
          "status": "OUT_OF_STOCK", "addedAt": "…" }
      ],
      "subtotal": 0
    }
  ],
  "lineCount": 2, "itemCount": 3, "itemsSubtotal": 70000, "currency": "MAD",
  "shippingFee": null, "readyForCheckout": false, "updatedAt": "2026-12-20T18:02:00Z"
}
```

- **Amounts are in centimes** (35000 = 350.00 MAD), like everywhere else.
- **Prices are today's.** The cart stores no price: a price change shows at once, never hidden.
- **Groups** come in the order their first product was added; lines in the order they were added.
- `itemCount` adds up the quantities; `lineCount` counts the products.
- `shippingFee` is `null`: it is quoted per artisan for an address at checkout
  ([orders](../orders/README.md#1-quote)).
- `updatedAt` is `null` before the first item.

### Line status

| `status` | Meaning | What the page shows |
|---|---|---|
| `AVAILABLE` | Can be bought as it is | The line, with `lineTotal` |
| `NOT_ENOUGH_STOCK` | Fewer than `quantity` left (`stock` says how many) | "Only 2 left", offer to lower the quantity |
| `OUT_OF_STOCK` | None left | "Out of stock", offer to remove it |
| `UNAVAILABLE` | Off the marketplace, or no longer sold online | "No longer available", offer to remove it. `unitPrice`, `stock` and `coverUrl` are `null`; `name` stays when known |

Only `AVAILABLE` lines count in `subtotal` and `itemsSubtotal`. `readyForCheckout` is `true` when
the cart has at least one line and **every** line is `AVAILABLE`. A line is never removed for the
client: they decide.

Nothing is reserved while the product sits in the cart: the stock is taken at checkout, which
checks it again.

## Adding and changing

`PUT /api/client/cart/items/{productId}` with `{ "quantity": n }` sets the quantity **to n**: it
is not an increment. For an "Add to cart" button, send the current quantity + 1, or 1 when the
product is not in the cart yet.

- `quantity`: 1 to 99, and at most the `stock`. To remove a product, `DELETE` it.
- At most **50 different products**.
- Only a product on the marketplace with the sale option can be added. Workshops are booked, not
  bought: see [bookings](../bookings/README.md).

| Status | When |
|---|---|
| `400 VALIDATION_ERROR` | `quantity` missing, below 1 or above 99 |
| `404 NOT_FOUND` | No product on the marketplace has this id (also a line that became `UNAVAILABLE`: remove it) |
| `409 CART_PRODUCT_NOT_FOR_SALE` | The product exists but is not sold online (workshop only) |
| `409 CART_NOT_ENOUGH_STOCK` | More than the stock: `details.stock` (0 when sold out) and `details.productId` |
| `409 CART_LINE_LIMIT_REACHED` | Already 50 products |

`DELETE /api/client/cart/items/{productId}` and `DELETE /api/client/cart` always answer `200`,
even when there was nothing to remove.

## A visitor's cart

The marketplace is open without signing in (D-25), so a visitor can fill a cart **in the
browser** (`localStorage`): `[{ productId, quantity }]`, drawn with the public product data. When
they sign in, the page sends it once and then forgets it:

```
POST /api/client/cart/merge
{ "items": [ { "productId": "…", "quantity": 2 }, { "productId": "…", "quantity": 1 } ] }
```

```json
{
  "cart": { "…": "the cart, as above" },
  "adjustments": [
    { "productId": "…", "reason": "QUANTITY_REDUCED", "quantity": 5 },
    { "productId": "…", "reason": "PRODUCT_UNAVAILABLE", "quantity": null }
  ]
}
```

- A product already in the saved cart gets **both quantities added**; the same product twice in
  `items` too.
- **Nothing is refused.** What cannot go in as sent is added as far as it can, or left out, and
  listed in `adjustments` so the page can say so:

  | `reason` | What happened |
  |---|---|
  | `QUANTITY_REDUCED` | Added, but only `quantity` (the stock, or 99) |
  | `OUT_OF_STOCK` | Not added: none left |
  | `PRODUCT_UNAVAILABLE` | Not added: not on the marketplace, not sold online, or unknown id |
  | `LINE_LIMIT_REACHED` | Not added: the cart already has 50 products |

- At most 50 `items`, each `quantity` 1 to 99 (`400` otherwise). `{ "items": [] }` just returns
  the cart.

A closed account's cart is deleted with it.
