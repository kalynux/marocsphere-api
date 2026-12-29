# Cart and checkout

> For: the landing site (visitors and clients). Added 2026-12-25 (P1.0), last changed 2026-12-29 (P5.2).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

A client fills one cart with products of any number of artisans. At checkout the server prices the
shipping to one address, then makes **one order per artisan**, all paid at once by one payment. The card
is charged at once. Nothing is reserved while a product sits in the cart; the stock is taken at checkout.
A visitor can fill a cart in the browser: it joins the client's cart when they sign in.

**Screens that need it:** "Add to cart" on the product page, cart page, checkout page, payment page.

## The flow

1. "Add to cart" → [`PUT /api/client/cart/items/{productId}`](#put-apiclientcartitemsproductid) with the quantity already in the cart + 1 → the whole cart comes back. A visitor's cart stays in the browser, as `[{ productId, quantity }]`.
2. A visitor with a cart signs in → [`POST /api/client/cart/merge`](#post-apiclientcartmerge) once → forget the browser's cart; show the adjustments.
3. The cart page → [`GET /api/client/cart`](#get-apiclientcart) → lines grouped by artisan. The client changes a quantity, or removes a line → [`DELETE /api/client/cart/items/{productId}`](#delete-apiclientcartitemsproductid).
4. `readyForCheckout` is `true` → the client chooses an address ([my-addresses.md](my-addresses.md)) → [`POST /api/client/checkout/quote`](#post-apiclientcheckoutquote) → the fees per artisan and the total. A group with a `problem` cannot be shipped there: they change the address or remove those products. With `NO_CUSTOMS_DATA`, only the products marked by `items[].problem` need to go.
5. They accept → [`POST /api/client/checkout`](#post-apiclientcheckout) → the orders and the payment.
6. They pay within 30 minutes ([paying](#paying)) → the orders are `TO_SHIP` ([orders.md](orders.md)) and the products leave the cart. After a reload → [`GET /api/client/checkout/{checkoutId}`](#get-apiclientcheckoutcheckoutid) to pay.
7. Declined, or not paid in time → the orders are `CANCELLED`, the stock goes back, the cart is as it was.

## Line statuses

| `status` | Meaning | What the page shows |
|---|---|---|
| `AVAILABLE` | Can be bought as it is | The line with its total |
| `NOT_ENOUGH_STOCK` | Fewer than `quantity` left | "Only `stock` left", offer to lower the quantity |
| `OUT_OF_STOCK` | None left | "Out of stock", offer to remove it |
| `UNAVAILABLE` | Off the marketplace, or not sold online any more | "No longer available", offer to remove it |

Only `AVAILABLE` lines count in the totals. The server never removes a line by itself.

## Adjustments

When a visitor's cart is merged, nothing is refused: what cannot go in as sent is listed.

| `reason` | What happened |
|---|---|
| `QUANTITY_REDUCED` | Added, but only `quantity` (the stock, or 99) |
| `OUT_OF_STOCK` | Not added: none left |
| `PRODUCT_UNAVAILABLE` | Not added: unknown, off the marketplace, or not sold online |
| `LINE_LIMIT_REACHED` | Not added: the cart already holds 50 products |

## Paying

The answer that asks for a payment carries a `provider` and a `clientSecret`. The page does what the
provider needs:

- **`stripe`**: show Stripe's Payment Element with that `clientSecret` and confirm it with Stripe.js
  (`stripe.confirmPayment(…)`), with the site's own publishable key (`pk_…`): the API never sends it.
  Stripe tells the server a few seconds later, so reload the item every 2 seconds or so (up to about
  30 seconds) until its `status` changes.
- **`fake`** (development and the public preview, where nothing is charged): show a pretend card form and
  call [`POST /api/public/fake-payments/confirm`](#post-apipublicfake-paymentsconfirm). The item has already changed when it answers.

## The cart

Every call on the cart answers the whole cart: draw it again from the answer. Prices are always today's.

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `groups[]` | array of objects | no | One per artisan: each will be one order and one parcel |
| `groups[].artisan` | object | no | Who sells and ships these lines |
| `groups[].artisan.id` | string | no | The artisan's id |
| `groups[].artisan.firstName` | string | yes | First name; `null` once the account is closed |
| `groups[].artisan.lastName` | string | yes | Last name; `null` once the account is closed |
| `groups[].artisan.city` | string | yes | City |
| `groups[].artisan.cooperativeName` | string | yes | Their cooperative; `null` when independent |
| `groups[].lines[]` | array of objects | no | The products |
| `groups[].lines[].productId` | string | no | The product |
| `groups[].lines[].name` | string | yes | Name; `null` when the product is unknown |
| `groups[].lines[].coverUrl` | string | yes | Image; `null` without one, or when `UNAVAILABLE` |
| `groups[].lines[].coverSizes` | object | yes | The cover in three sizes, `card`, `page` and `full`; `null` without a cover, when `UNAVAILABLE`, or for a photo sent before the sizes existed: [photos.md](photos.md) |
| `groups[].lines[].unitPrice` | integer | yes | Today's price, in centimes; `null` when `UNAVAILABLE` |
| `groups[].lines[].currency` | string | no | Always `MAD` |
| `groups[].lines[].quantity` | integer | no | Quantity wanted |
| `groups[].lines[].lineTotal` | integer | yes | Price of the line, in centimes; only when `AVAILABLE` |
| `groups[].lines[].stock` | integer | yes | Pieces left; `null` when `UNAVAILABLE` |
| `groups[].lines[].status` | string | no | Whether it can be bought ([line statuses](#line-statuses)). One of `AVAILABLE`, `NOT_ENOUGH_STOCK`, `OUT_OF_STOCK`, `UNAVAILABLE` |
| `groups[].lines[].addedAt` | string (UTC time) | no | When it was added |
| `groups[].subtotal` | integer | no | Total of the `AVAILABLE` lines, in centimes |
| `lineCount` | integer | no | Number of products |
| `itemCount` | integer | no | Sum of the quantities |
| `itemsSubtotal` | integer | no | Total of the `AVAILABLE` lines, in centimes |
| `currency` | string | no | Always `MAD` |
| `shippingFee` | integer | yes | Always `null`: the fees come with the checkout quote |
| `readyForCheckout` | boolean | no | `true` when there is at least one line and all are `AVAILABLE` |
| `updatedAt` | string (UTC time) | yes | When it last changed; `null` when it was never used |

```json
{
  "groups": [
    {
      "artisan": {
        "id": "5eed00030000000000000001",
        "firstName": "Fatima",
        "lastName": "Zahra",
        "city": "Safi",
        "cooperativeName": "Coopérative Poterie de Safi"
      },
      "lines": [
        {
          "productId": "5eed00090000000000000001",
          "name": "Tajine émaillé de Safi",
          "coverUrl": null,
          "coverSizes": null,
          "unitPrice": 35000,
          "currency": "MAD",
          "quantity": 2,
          "lineTotal": 70000,
          "stock": 12,
          "status": "AVAILABLE",
          "addedAt": "2026-12-25T10:24:39.351Z"
        }
      ],
      "subtotal": 70000
    }
  ],
  "lineCount": 1,
  "itemCount": 2,
  "itemsSubtotal": 70000,
  "currency": "MAD",
  "shippingFee": null,
  "readyForCheckout": true,
  "updatedAt": "2026-12-25T10:24:39.351Z"
}
```

## An order

The orders a checkout makes. [orders.md](orders.md) shows what happens to them after.

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | Its id |
| `reference` | string | no | The number people read out to each other |
| `checkoutId` | string | no | The checkout it was paid with; orders paid together share it |
| `artisan` | object | no | Who sells and ships it |
| `artisan.id` | string | no | The artisan's id |
| `artisan.firstName` | string | yes | First name; `null` once the account is closed |
| `artisan.lastName` | string | yes | Last name; `null` once the account is closed |
| `artisan.city` | string | yes | City |
| `artisan.cooperativeName` | string | yes | Their cooperative; `null` when independent |
| `client` | object | yes | Always `null` for the client |
| `client.id` | string | no | The client's profile id: use it to write to them |
| `client.userId` | string | no | Their account id |
| `client.firstName` | string | yes | First name; `null` once the account is closed |
| `client.lastName` | string | yes | Last name; `null` once the account is closed |
| `items[]` | array of objects | no | The products, as they were when bought |
| `items[].productId` | string | no | The product |
| `items[].name` | string | no | Name when it was bought |
| `items[].imageUrl` | string | yes | Image; `null` without one |
| `items[].unitPrice` | integer | no | Price of one piece, in centimes |
| `items[].quantity` | integer | no | Quantity |
| `items[].lineTotal` | integer | no | Price of the line, in centimes |
| `itemsSubtotal` | integer | no | Products, in centimes |
| `shippingFee` | integer | no | Shipping, in centimes |
| `total` | integer | no | Total, in centimes |
| `currency` | string | no | Always `MAD` |
| `commissionPercent` | number | yes | Always `null` for the client |
| `shippingAddress` | object | no | Where it goes, as it was when bought |
| `shippingAddress.id` | string | yes | The address's id; `null` on a pick-up or meeting address |
| `shippingAddress.fullName` | string | yes | Who receives the parcel, or whom to ask for |
| `shippingAddress.phone` | string | yes | Their phone number |
| `shippingAddress.line1` | string | yes | Street and number |
| `shippingAddress.line2` | string | yes | Second line |
| `shippingAddress.city` | string | no | City |
| `shippingAddress.postalCode` | string | yes | Postal code |
| `shippingAddress.countryCode` | string | no | Country, ISO 3166 code (`MA`, `FR`) |
| `shippingAddress.isDefault` | boolean | yes | Whether it is the default; `null` on a pick-up or meeting address |
| `shipping` | object | no | How it is sent |
| `shipping.carrier` | string | no | The carrier: `fake` until DHL is connected |
| `shipping.service` | string | no | The carrier's service |
| `shipping.estimatedDays` | integer | no | Days in transit |
| `shipping.international` | boolean | no | Sent outside Morocco |
| `status` | string | no | `AWAITING_PAYMENT` until it is paid; the others are in [orders.md](orders.md) |
| `paymentStatus` | string | no | Where its money stands: `PENDING`, `PAID`, `PARTIALLY_REFUNDED`, `REFUNDED`, `FAILED` (declined) or `CANCELLED` (never paid) |
| `paymentDueBy` | string (UTC time) | yes | The client must pay before |
| `paidAt` | string (UTC time) | yes | When it was paid |
| `shipBy` | string (UTC time) | yes | The artisan must ship before; past it the order is cancelled and refunded |
| `shippedAt` | string (UTC time) | yes | When it was shipped |
| `deliveredAt` | string (UTC time) | yes | When it was delivered |
| `tracking` | object | yes | The parcel; `null` until it is shipped |
| `tracking.carrier` | string | no | The carrier: `fake` until DHL is connected |
| `tracking.service` | string | no | The carrier's service |
| `tracking.trackingNumber` | string | no | The number to follow the parcel |
| `tracking.status` | string | no | Where the parcel is. One of `LABEL_CREATED`, `PICKED_UP`, `IN_TRANSIT`, `OUT_FOR_DELIVERY`, `DELIVERED`, `EXCEPTION`, `RETURNED` |
| `tracking.events[]` | array of objects | no | The parcel's journey, oldest first |
| `tracking.events[].status` | string | no | The step. One of `LABEL_CREATED`, `PICKED_UP`, `IN_TRANSIT`, `OUT_FOR_DELIVERY`, `DELIVERED`, `EXCEPTION`, `RETURNED` |
| `tracking.events[].at` | string (UTC time) | no | When |
| `tracking.events[].description` | string | no | The carrier's words, in English: prefer a text for `status` |
| `tracking.events[].location` | string | yes | Where |
| `tracking.pickupDate` | string (`yyyy-MM-dd`) | yes | Always `null` for the client |
| `refundedAmount` | integer | no | Given back so far, in centimes |
| `cancellationReason` | string | yes | Why it was cancelled |
| `cancelledBy` | string | yes | `CLIENT`, `ARTISAN`, `ADMIN` or `SYSTEM` |
| `clientSecret` | string | yes | What the payment form needs, while the order waits for its payment |
| `statusHistory[]` | array of objects | yes | Always `null` for the client |
| `statusHistory[].from` | string | yes | The status before; `null` for the first entry. One of `AWAITING_PAYMENT`, `TO_SHIP`, `SHIPPED`, `DELIVERED`, `DELIVERY_FAILED`, `RETURNED`, `CANCELLED` |
| `statusHistory[].to` | string | no | The status after. One of `AWAITING_PAYMENT`, `TO_SHIP`, `SHIPPED`, `DELIVERED`, `DELIVERY_FAILED`, `RETURNED`, `CANCELLED` |
| `statusHistory[].at` | string (UTC time) | no | When |
| `statusHistory[].byUserId` | string | yes | The account that did it; `null` for the system |
| `statusHistory[].byRole` | string | no | Their role, or `SYSTEM` |
| `statusHistory[].reason` | string | yes | The reason given |
| `refunds[]` | array of objects | yes | Always `null` for the client |
| `refunds[].amount` | integer | no | Given back, in centimes |
| `refunds[].reason` | string | yes | Why |
| `refunds[].at` | string (UTC time) | no | When |
| `refunds[].byUserId` | string | yes | The account that did it; `null` for the system |
| `refunds[].atProvider` | boolean | no | `true` when it was made in Stripe's dashboard |
| `paymentId` | string | yes | Always `null` for the client |
| `createdAt` | string (UTC time) | no | When it was created |
| `updatedAt` | string (UTC time) | no | When it last changed |

```json
{
  "id": "6b2e446730a1b2a0d4b9fe25",
  "reference": "MS-O-DRMCR7",
  "checkoutId": "6b2e446730a1b2a0d4b9fe24",
  "artisan": {
    "id": "5eed00030000000000000001",
    "firstName": "Fatima",
    "lastName": "Zahra",
    "city": "Safi",
    "cooperativeName": "Coopérative Poterie de Safi"
  },
  "client": null,
  "items": [
    {
      "productId": "5eed00090000000000000001",
      "name": "Tajine émaillé de Safi",
      "imageUrl": null,
      "unitPrice": 35000,
      "quantity": 2,
      "lineTotal": 70000
    }
  ],
  "itemsSubtotal": 70000,
  "shippingFee": 105000,
  "total": 175000,
  "currency": "MAD",
  "commissionPercent": null,
  "shippingAddress": {
    "id": "6b2e446030a1b2a0d4b9fdda",
    "fullName": "Amina Tazi",
    "phone": "+33 6 00 00 00 04",
    "line1": "6 avenue des Roses",
    "line2": "Bâtiment B",
    "city": "Lyon",
    "postalCode": "69003",
    "countryCode": "FR",
    "isDefault": true
  },
  "shipping": { "carrier": "fake", "service": "EXPRESS_WORLDWIDE", "estimatedDays": 5, "international": true },
  "status": "TO_SHIP",
  "paymentStatus": "PAID",
  "paymentDueBy": "2026-12-25T10:54:39.961Z",
  "paidAt": "2026-12-25T10:24:40.165Z",
  "shipBy": "2026-12-30T10:24:40.165Z",
  "shippedAt": null,
  "deliveredAt": null,
  "tracking": null,
  "refundedAmount": 0,
  "cancellationReason": null,
  "cancelledBy": null,
  "clientSecret": null,
  "statusHistory": null,
  "refunds": null,
  "paymentId": null,
  "createdAt": "2026-12-25T10:24:39.992Z",
  "updatedAt": "2026-12-25T10:24:40.166Z"
}
```

## Endpoints

| Endpoint | What it does |
|---|---|
| [`GET /api/client/cart`](#get-apiclientcart) | My cart. |
| [`PUT /api/client/cart/items/{productId}`](#put-apiclientcartitemsproductid) | Adds a product, or sets its quantity. |
| [`DELETE /api/client/cart/items/{productId}`](#delete-apiclientcartitemsproductid) | Removes a product. |
| [`DELETE /api/client/cart`](#delete-apiclientcart) | Empties the cart. |
| [`POST /api/client/cart/merge`](#post-apiclientcartmerge) | Adds the visitor's cart to the client's, once, right after the sign-in. |
| [`POST /api/client/checkout/quote`](#post-apiclientcheckoutquote) | Prices the whole cart for one address. |
| [`POST /api/client/checkout`](#post-apiclientcheckout) | Turns the quote into orders and one payment. |
| [`GET /api/client/checkout/{checkoutId}`](#get-apiclientcheckoutcheckoutid) | A checkout again, to pay after a reload. |
| [`POST /api/public/fake-payments/confirm`](#post-apipublicfake-paymentsconfirm) | Plays the outcome of a payment, where the server runs with the `fake` provider. |

### `GET /api/client/cart`

My cart.

| | |
|---|---|
| Who may call it | A signed-in `CLIENT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Example request**

```http
GET /api/client/cart HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [the cart](#the-cart) |

```json
{
  "success": true,
  "data": {
    "groups": [
      {
        "artisan": {
          "id": "5eed00030000000000000001",
          "firstName": "Fatima",
          "lastName": "Zahra",
          "city": "Safi",
          "cooperativeName": "Coopérative Poterie de Safi"
        },
        "lines": [
          {
            "productId": "5eed00090000000000000001",
            "name": "Tajine émaillé de Safi",
            "coverUrl": null,
            "coverSizes": null,
            "unitPrice": 35000,
            "currency": "MAD",
            "quantity": 2,
            "lineTotal": 70000,
            "stock": 12,
            "status": "AVAILABLE",
            "addedAt": "2026-12-20T18:00:00Z"
          }
        ],
        "subtotal": 70000
      },
      {
        "artisan": {
          "id": "5eed00030000000000000002",
          "firstName": "Youssef",
          "lastName": "Benali",
          "city": "Fès",
          "cooperativeName": null
        },
        "lines": [
          {
            "productId": "5eed00090000000000000003",
            "name": "Sac en cuir de Chouara",
            "coverUrl": null,
            "coverSizes": null,
            "unitPrice": 120000,
            "currency": "MAD",
            "quantity": 1,
            "lineTotal": 120000,
            "stock": 5,
            "status": "AVAILABLE",
            "addedAt": "2026-12-20T18:01:00Z"
          },
          {
            "productId": "5eed00090000000000000004",
            "name": "Babouches brodées",
            "coverUrl": null,
            "coverSizes": null,
            "unitPrice": 45000,
            "currency": "MAD",
            "quantity": 1,
            "lineTotal": null,
            "stock": 0,
            "status": "OUT_OF_STOCK",
            "addedAt": "2026-12-20T18:02:00Z"
          }
        ],
        "subtotal": 120000
      }
    ],
    "lineCount": 3,
    "itemCount": 4,
    "itemsSubtotal": 190000,
    "currency": "MAD",
    "shippingFee": null,
    "readyForCheckout": false,
    "updatedAt": "2026-12-25T10:24:28.053Z"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |

**Paging and sorting:** not a list.

### `PUT /api/client/cart/items/{productId}`

Adds a product, or sets its quantity.

| | |
|---|---|
| Who may call it | A signed-in `CLIENT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None: no stock is reserved |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `productId` | string (24 hex characters) | The product |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `quantity` | integer | yes | 1 to 99 | — | The quantity wanted: it replaces the one in the cart, it is not added |

**Example request**

```http
PUT /api/client/cart/items/5eed00090000000000000001 HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{ "quantity": 2 }
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [the cart](#the-cart) |

```json
{
  "success": true,
  "data": {
    "groups": [
      {
        "artisan": {
          "id": "5eed00030000000000000001",
          "firstName": "Fatima",
          "lastName": "Zahra",
          "city": "Safi",
          "cooperativeName": "Coopérative Poterie de Safi"
        },
        "lines": [
          {
            "productId": "5eed00090000000000000001",
            "name": "Tajine émaillé de Safi",
            "coverUrl": null,
            "coverSizes": null,
            "unitPrice": 35000,
            "currency": "MAD",
            "quantity": 2,
            "lineTotal": 70000,
            "stock": 12,
            "status": "AVAILABLE",
            "addedAt": "2026-12-25T10:24:39.351Z"
          }
        ],
        "subtotal": 70000
      }
    ],
    "lineCount": 1,
    "itemCount": 2,
    "itemsSubtotal": 70000,
    "currency": "MAD",
    "shippingFee": null,
    "readyForCheckout": true,
    "updatedAt": "2026-12-25T10:24:39.351Z"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | A field is missing or wrong: `details.fields` names each one | Show each message under its field |
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value has the wrong type | A generic error: it is a bug in the app |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No product on the marketplace has this id | "No longer available", offer to remove it |
| 409 | `CART_PRODUCT_NOT_FOR_SALE` | The product exists but is not sold online (workshop only) | Offer to book the workshop |
| 409 | `CART_NOT_ENOUGH_STOCK` | More than the stock: `details.stock`, `details.productId` | "Only N left" |
| 409 | `CART_LINE_LIMIT_REACHED` | Already 50 different products | Say the limit |
| 409 | `CONFLICT` | The cart was changed at the same moment, for example in another tab | Reload the cart |

Example, `409 CART_NOT_ENOUGH_STOCK`:

```json
{
  "success": false,
  "requestId": "5fb4c63a-7f3b-4808-a34f-b0972dc14a7b",
  "error": {
    "code": "CART_NOT_ENOUGH_STOCK",
    "message": "Only 5 left in stock",
    "statusCode": 409,
    "details": { "productId": "5eed00090000000000000003", "stock": 5 }
  }
}
```

**Paging and sorting:** not a list.

### `DELETE /api/client/cart/items/{productId}`

Removes a product. It succeeds even when the product was not there.

| | |
|---|---|
| Who may call it | A signed-in `CLIENT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `productId` | string (24 hex characters) | The product |

**Example request**

```http
DELETE /api/client/cart/items/5eed00090000000000000003 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [the cart](#the-cart) |

```json
{
  "success": true,
  "data": {
    "groups": [
      {
        "artisan": {
          "id": "5eed00030000000000000001",
          "firstName": "Fatima",
          "lastName": "Zahra",
          "city": "Safi",
          "cooperativeName": "Coopérative Poterie de Safi"
        },
        "lines": [
          {
            "productId": "5eed00090000000000000001",
            "name": "Tajine émaillé de Safi",
            "coverUrl": null,
            "coverSizes": null,
            "unitPrice": 35000,
            "currency": "MAD",
            "quantity": 2,
            "lineTotal": 70000,
            "stock": 12,
            "status": "AVAILABLE",
            "addedAt": "2026-12-25T10:24:39.351Z"
          }
        ],
        "subtotal": 70000
      },
      {
        "artisan": {
          "id": "5eed00030000000000000003",
          "firstName": "Khadija",
          "lastName": "Amrani",
          "city": "Taznakht",
          "cooperativeName": "Coopérative de Tissage de Taznakht"
        },
        "lines": [
          {
            "productId": "5eed00090000000000000005",
            "name": "Tapis de Taznakht",
            "coverUrl": null,
            "coverSizes": null,
            "unitPrice": 650000,
            "currency": "MAD",
            "quantity": 1,
            "lineTotal": 650000,
            "stock": 2,
            "status": "AVAILABLE",
            "addedAt": "2026-12-25T10:24:39.436Z"
          }
        ],
        "subtotal": 650000
      }
    ],
    "lineCount": 2,
    "itemCount": 3,
    "itemsSubtotal": 720000,
    "currency": "MAD",
    "shippingFee": null,
    "readyForCheckout": true,
    "updatedAt": "2026-12-25T10:24:39.554Z"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 409 | `CONFLICT` | The cart was changed at the same moment, for example in another tab | Reload the cart |

**Paging and sorting:** not a list.

### `DELETE /api/client/cart`

Empties the cart.

| | |
|---|---|
| Who may call it | A signed-in `CLIENT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Example request**

```http
DELETE /api/client/cart HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [the cart](#the-cart) |
| `message` | string | no | `"Cart emptied"`: a note for developers, not for the screen |

```json
{
  "success": true,
  "data": {
    "groups": [],
    "lineCount": 0,
    "itemCount": 0,
    "itemsSubtotal": 0,
    "currency": "MAD",
    "shippingFee": null,
    "readyForCheckout": false,
    "updatedAt": "2026-12-25T10:24:42.463Z"
  },
  "message": "Cart emptied"
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 409 | `CONFLICT` | The cart was changed at the same moment, for example in another tab | Reload the cart |

**Paging and sorting:** not a list.

### `POST /api/client/cart/merge`

Adds the visitor's cart to the client's, once, right after the sign-in.

| | |
|---|---|
| Who may call it | A signed-in `CLIENT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | Quantities of a product in both carts are added |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `items` | array of objects | yes | ≤ 50 entries | — | The visitor's cart; may be empty |
| `items[].productId` | string | yes | not blank | — | The product |
| `items[].quantity` | integer | yes | 1 to 99 | — | Added to the quantity already in the cart |

**Example request**

```http
POST /api/client/cart/merge HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{
  "items": [
    { "productId": "5eed00090000000000000003", "quantity": 9 },
    { "productId": "5eed00090000000000000004", "quantity": 1 }
  ]
}
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data.cart` | object | no | The cart after the merge ([the cart](#the-cart)) |
| `data.adjustments[]` | array of objects | no | What could not go in as sent; empty when all did |
| `data.adjustments[].productId` | string | no | The product |
| `data.adjustments[].reason` | string | no | What happened ([adjustments](#adjustments)). One of `PRODUCT_UNAVAILABLE`, `OUT_OF_STOCK`, `LINE_LIMIT_REACHED`, `QUANTITY_REDUCED` |
| `data.adjustments[].quantity` | integer | yes | The quantity now in the cart, for `QUANTITY_REDUCED`; `null` otherwise |

```json
{
  "success": true,
  "data": {
    "cart": {
      "groups": [
        {
          "artisan": {
            "id": "5eed00030000000000000001",
            "firstName": "Fatima",
            "lastName": "Zahra",
            "city": "Safi",
            "cooperativeName": "Coopérative Poterie de Safi"
          },
          "lines": [
            {
              "productId": "5eed00090000000000000001",
              "name": "Tajine émaillé de Safi",
              "coverUrl": null,
              "coverSizes": null,
              "unitPrice": 35000,
              "currency": "MAD",
              "quantity": 2,
              "lineTotal": 70000,
              "stock": 12,
              "status": "AVAILABLE",
              "addedAt": "2026-12-25T10:24:39.351Z"
            }
          ],
          "subtotal": 70000
        },
        {
          "artisan": {
            "id": "5eed00030000000000000003",
            "firstName": "Khadija",
            "lastName": "Amrani",
            "city": "Taznakht",
            "cooperativeName": "Coopérative de Tissage de Taznakht"
          },
          "lines": [
            {
              "productId": "5eed00090000000000000005",
              "name": "Tapis de Taznakht",
              "coverUrl": null,
              "coverSizes": null,
              "unitPrice": 650000,
              "currency": "MAD",
              "quantity": 1,
              "lineTotal": 650000,
              "stock": 2,
              "status": "AVAILABLE",
              "addedAt": "2026-12-25T10:24:39.436Z"
            }
          ],
          "subtotal": 650000
        },
        {
          "artisan": {
            "id": "5eed00030000000000000002",
            "firstName": "Youssef",
            "lastName": "Benali",
            "city": "Fès",
            "cooperativeName": null
          },
          "lines": [
            {
              "productId": "5eed00090000000000000003",
              "name": "Sac en cuir de Chouara",
              "coverUrl": null,
              "coverSizes": null,
              "unitPrice": 120000,
              "currency": "MAD",
              "quantity": 5,
              "lineTotal": 600000,
              "stock": 5,
              "status": "AVAILABLE",
              "addedAt": "2026-12-25T10:24:39.499Z"
            }
          ],
          "subtotal": 600000
        }
      ],
      "lineCount": 3,
      "itemCount": 8,
      "itemsSubtotal": 1320000,
      "currency": "MAD",
      "shippingFee": null,
      "readyForCheckout": true,
      "updatedAt": "2026-12-25T10:24:39.499Z"
    },
    "adjustments": [
      { "productId": "5eed00090000000000000003", "reason": "QUANTITY_REDUCED", "quantity": 5 },
      { "productId": "5eed00090000000000000004", "reason": "OUT_OF_STOCK", "quantity": null }
    ]
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | A field is missing or wrong: `details.fields` names each one | Show each message under its field |
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value has the wrong type | A generic error: it is a bug in the app |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 409 | `CONFLICT` | The cart was changed at the same moment, for example in another tab | Reload the cart |

**Paging and sorting:** not a list.

### `POST /api/client/checkout/quote`

Prices the whole cart for one address. The quote is good for 15 minutes; nothing is reserved.

| | |
|---|---|
| Who may call it | A signed-in `CLIENT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `addressId` | string | yes | not blank | — | One of the client's saved addresses |

Answers when a part cannot be shipped: `shippable` is `false`, and that group has a `problem`.

**Example request**

```http
POST /api/client/checkout/quote HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{ "addressId": "6b2e446030a1b2a0d4b9fdda" }
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data.quoteId` | string | yes | Send it to check out; `null` when `shippable` is `false` |
| `data.expiresAt` | string (UTC time) | yes | The quote is good until then (15 minutes); `null` when `shippable` is `false` |
| `data.address` | object | no | The delivery address |
| `data.address.id` | string | yes | The address's id; `null` on a pick-up or meeting address |
| `data.address.fullName` | string | yes | Who receives the parcel, or whom to ask for |
| `data.address.phone` | string | yes | Their phone number |
| `data.address.line1` | string | yes | Street and number |
| `data.address.line2` | string | yes | Second line |
| `data.address.city` | string | no | City |
| `data.address.postalCode` | string | yes | Postal code |
| `data.address.countryCode` | string | no | Country, ISO 3166 code (`MA`, `FR`) |
| `data.address.isDefault` | boolean | yes | Whether it is the default; `null` on a pick-up or meeting address |
| `data.groups[]` | array of objects | no | One parcel per artisan |
| `data.groups[].artisan` | object | no | Who ships this parcel |
| `data.groups[].artisan.id` | string | no | The artisan's id |
| `data.groups[].artisan.firstName` | string | yes | First name; `null` once the account is closed |
| `data.groups[].artisan.lastName` | string | yes | Last name; `null` once the account is closed |
| `data.groups[].artisan.city` | string | yes | City |
| `data.groups[].artisan.cooperativeName` | string | yes | Their cooperative; `null` when independent |
| `data.groups[].items[]` | array of objects | no | The products |
| `data.groups[].items[].productId` | string | no | The product |
| `data.groups[].items[].name` | string | no | Name |
| `data.groups[].items[].imageUrl` | string | yes | Image; `null` without one |
| `data.groups[].items[].unitPrice` | integer | no | Price of one piece, in centimes |
| `data.groups[].items[].quantity` | integer | no | Quantity |
| `data.groups[].items[].lineTotal` | integer | no | Price of the line, in centimes |
| `data.groups[].items[].problem` | string | yes | `NO_CUSTOMS_DATA` on each product that cannot be sent to this address for that reason; `null` otherwise, also when the whole group has another `problem` |
| `data.groups[].itemsSubtotal` | integer | no | Products, in centimes |
| `data.groups[].shippingFee` | integer | yes | Shipping, in centimes; `null` with a `problem` |
| `data.groups[].service` | string | yes | The carrier's service, for example `DOMESTIC` or `EXPRESS_WORLDWIDE`; `null` with a `problem` |
| `data.groups[].estimatedDays` | integer | yes | Days in transit; `null` with a `problem` |
| `data.groups[].international` | boolean | no | Sent outside Morocco |
| `data.groups[].dutiesPaidByRecipient` | boolean | no | The client pays duties and taxes on delivery: say so before they pay |
| `data.groups[].problem` | string | yes | Why this part cannot be shipped to the address: `NO_PICKUP_ADDRESS` (the artisan has no pick-up address yet), `NO_EXPORT` (the artisan does not ship abroad) or `NO_CUSTOMS_DATA` (a product cannot be sent abroad yet: its `items[].problem` says which) |
| `data.itemsTotal` | integer | no | Products, in centimes |
| `data.shippingTotal` | integer | yes | Shipping, in centimes; `null` when `shippable` is `false` |
| `data.total` | integer | yes | To pay, in centimes; `null` when `shippable` is `false` |
| `data.currency` | string | no | Always `MAD` |
| `data.shippable` | boolean | no | `false` when a group has a `problem` |

```json
{
  "success": true,
  "data": {
    "quoteId": "6b2e446730a1b2a0d4b9fe23",
    "expiresAt": "2026-12-25T10:39:39.910Z",
    "address": {
      "id": "6b2e446030a1b2a0d4b9fdda",
      "fullName": "Amina Tazi",
      "phone": "+33 6 00 00 00 04",
      "line1": "6 avenue des Roses",
      "line2": "Bâtiment B",
      "city": "Lyon",
      "postalCode": "69003",
      "countryCode": "FR",
      "isDefault": true
    },
    "groups": [
      {
        "artisan": {
          "id": "5eed00030000000000000001",
          "firstName": "Fatima",
          "lastName": "Zahra",
          "city": "Safi",
          "cooperativeName": "Coopérative Poterie de Safi"
        },
        "items": [
          {
            "productId": "5eed00090000000000000001",
            "name": "Tajine émaillé de Safi",
            "imageUrl": null,
            "unitPrice": 35000,
            "quantity": 2,
            "lineTotal": 70000,
            "problem": null
          }
        ],
        "itemsSubtotal": 70000,
        "shippingFee": 105000,
        "service": "EXPRESS_WORLDWIDE",
        "estimatedDays": 5,
        "international": true,
        "dutiesPaidByRecipient": true,
        "problem": null
      },
      {
        "artisan": {
          "id": "5eed00030000000000000002",
          "firstName": "Youssef",
          "lastName": "Benali",
          "city": "Fès",
          "cooperativeName": null
        },
        "items": [
          {
            "productId": "5eed00090000000000000003",
            "name": "Sac en cuir de Chouara",
            "imageUrl": null,
            "unitPrice": 120000,
            "quantity": 1,
            "lineTotal": 120000,
            "problem": null
          }
        ],
        "itemsSubtotal": 120000,
        "shippingFee": 49000,
        "service": "EXPRESS_WORLDWIDE",
        "estimatedDays": 5,
        "international": true,
        "dutiesPaidByRecipient": true,
        "problem": null
      }
    ],
    "itemsTotal": 190000,
    "shippingTotal": 154000,
    "total": 344000,
    "currency": "MAD",
    "shippable": true
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value has the wrong type | A generic error: it is a bug in the app |
| 400 | `VALIDATION_ERROR` | `addressId` is missing, or is not one of my addresses | Ask for an address |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 409 | `CHECKOUT_CART_NOT_READY` | The cart is empty, or a line is not `AVAILABLE` | Back to the cart |
| 503 | `SHIPPING_UNAVAILABLE` | The carrier did not answer | "Try again in a moment" |

**Paging and sorting:** not a list.

### `POST /api/client/checkout`

Turns the quote into orders and one payment. The same `quoteId` again answers the same checkout: a double click makes no second order.

| | |
|---|---|
| Who may call it | A signed-in `CLIENT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | Takes the stock for 30 minutes; creates the orders and the payment |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `quoteId` | string | yes | not blank | — | The quote the client accepts |

**Example request**

```http
POST /api/client/checkout HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{ "quoteId": "6b2e446730a1b2a0d4b9fe23" }
```

**Success: `201 Created`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data.checkoutId` | string | no | The checkout's id: keep it in the page's address, to pay after a reload |
| `data.orders` | array of objects | no | One per artisan ([an order](#an-order)) |
| `data.total` | integer | no | To pay for all of them, in centimes |
| `data.currency` | string | no | Always `MAD` |
| `data.paymentDueBy` | string (UTC time) | yes | Pay before (30 minutes); the stock is held until then |
| `data.payment` | object | no | How to pay |
| `data.payment.paymentId` | string | no | The payment's id |
| `data.payment.provider` | string | no | `stripe` or `fake` ([paying](#paying)) |
| `data.payment.status` | string | no | Status of the payment. One of `REQUIRES_PAYMENT`, `AUTHORIZED`, `CAPTURED`, `CANCELLED`, `FAILED`, `PARTIALLY_REFUNDED`, `REFUNDED` |
| `data.payment.clientSecret` | string | yes | What the payment form needs; `null` once the payment no longer waits |

```json
{
  "success": true,
  "data": {
    "checkoutId": "6b2e446730a1b2a0d4b9fe24",
    "orders": [
      {
        "id": "6b2e446730a1b2a0d4b9fe25",
        "reference": "MS-O-DRMCR7",
        "status": "AWAITING_PAYMENT",
        "total": 175000,
        "…": "the other fields of an order"
      },
      {
        "id": "6b2e446730a1b2a0d4b9fe26",
        "reference": "MS-O-8MZ4X7",
        "status": "AWAITING_PAYMENT",
        "total": 169000,
        "…": "the other fields of an order"
      }
    ],
    "total": 344000,
    "currency": "MAD",
    "paymentDueBy": "2026-12-25T10:54:39.961Z",
    "payment": {
      "paymentId": "6b2e446830a1b2a0d4b9fe27",
      "provider": "fake",
      "status": "REQUIRES_PAYMENT",
      "clientSecret": "fake_pi_6b2e44…_secret_…"
    }
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | A field is missing or wrong: `details.fields` names each one | Show each message under its field |
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value has the wrong type | A generic error: it is a bug in the app |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 403 | `EMAIL_NOT_VERIFIED` | The person has not confirmed their email address yet: nothing was done | "Confirm your address first", with "Send again" ([email-verification.md](email-verification.md)) |
| 404 | `NOT_FOUND` | No such quote of mine | Ask for a new quote |
| 409 | `CHECKOUT_QUOTE_EXPIRED` | The quote is older than 15 minutes | Ask for a new quote and show the new total |
| 409 | `CHECKOUT_QUOTE_STALE` | The cart, a price or a product changed since the quote | Ask for a new quote and show the new total |
| 409 | `CART_NOT_ENOUGH_STOCK` | Someone bought it first: `details.productId`, `details.stock` | Back to the cart |
| 409 | `CONFLICT` | Many people are buying at the same moment | "Try again" |
| 503 | `PAYMENT_UNAVAILABLE` | The payment could not start: nothing was bought | "Try again in a moment" |

**Paging and sorting:** not a list.

### `GET /api/client/checkout/{checkoutId}`

A checkout again, to pay after a reload.

| | |
|---|---|
| Who may call it | A signed-in `CLIENT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `checkoutId` | string (24 hex characters) | The checkout |

**Example request**

```http
GET /api/client/checkout/6b2e446730a1b2a0d4b9fe24 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data.checkoutId` | string | no | The checkout's id: keep it in the page's address, to pay after a reload |
| `data.orders` | array of objects | no | One per artisan ([an order](#an-order)) |
| `data.total` | integer | no | To pay for all of them, in centimes |
| `data.currency` | string | no | Always `MAD` |
| `data.paymentDueBy` | string (UTC time) | yes | Pay before (30 minutes); the stock is held until then |
| `data.payment` | object | no | How to pay |
| `data.payment.paymentId` | string | no | The payment's id |
| `data.payment.provider` | string | no | `stripe` or `fake` ([paying](#paying)) |
| `data.payment.status` | string | no | Status of the payment. One of `REQUIRES_PAYMENT`, `AUTHORIZED`, `CAPTURED`, `CANCELLED`, `FAILED`, `PARTIALLY_REFUNDED`, `REFUNDED` |
| `data.payment.clientSecret` | string | yes | What the payment form needs; `null` once the payment no longer waits |

```json
{
  "success": true,
  "data": {
    "checkoutId": "6b2e446730a1b2a0d4b9fe24",
    "orders": [
      {
        "id": "6b2e446730a1b2a0d4b9fe25",
        "reference": "MS-O-DRMCR7",
        "status": "AWAITING_PAYMENT",
        "total": 175000,
        "…": "the other fields of an order"
      },
      {
        "id": "6b2e446730a1b2a0d4b9fe26",
        "reference": "MS-O-8MZ4X7",
        "status": "AWAITING_PAYMENT",
        "total": 169000,
        "…": "the other fields of an order"
      }
    ],
    "total": 344000,
    "currency": "MAD",
    "paymentDueBy": "2026-12-25T10:54:39.961Z",
    "payment": {
      "paymentId": "6b2e446830a1b2a0d4b9fe27",
      "provider": "fake",
      "status": "REQUIRES_PAYMENT",
      "clientSecret": "fake_pi_6b2e44…_secret_…"
    }
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such checkout of mine | Go to my orders |

**Paging and sorting:** not a list.

### `POST /api/public/fake-payments/confirm`

Plays the outcome of a payment, where the server runs with the `fake` provider. It does not exist in production (`404`).

| | |
|---|---|
| Who may call it | Anyone, signed in or not |
| Authentication | None |
| Rate limit | None |
| Side effects | `SUCCEEDED`: the orders become `TO_SHIP` and the products leave the cart. `FAILED` or `CANCELED`: the orders are `CANCELLED` and the stock goes back. `REQUIRES_ACTION`: nothing, they lapse after 30 minutes |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `clientSecret` | string | yes | not blank | — | The payment's `clientSecret` |
| `result` | string | no | `SUCCEEDED`, `REQUIRES_ACTION`, `FAILED`, `CANCELED` | the server's setting, normally `SUCCEEDED` | The outcome to play |

**Example request**

```http
POST /api/public/fake-payments/confirm HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{
  "clientSecret": "fake_pi_6b2e44…_secret_…",
  "result": "SUCCEEDED"
}
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data.paymentId` | string | no | The payment's id |
| `data.result` | string | no | The outcome played |
| `data.status` | string | no | Status of the payment now. One of `REQUIRES_PAYMENT`, `AUTHORIZED`, `CAPTURED`, `CANCELLED`, `FAILED`, `PARTIALLY_REFUNDED`, `REFUNDED` |

```json
{
  "success": true,
  "data": { "paymentId": "6b2e446830a1b2a0d4b9fe27", "result": "SUCCEEDED", "status": "CAPTURED" }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | A field is missing or wrong: `details.fields` names each one | Show each message under its field |
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value has the wrong type | A generic error: it is a bug in the app |
| 404 | `NOT_FOUND` | Unknown `clientSecret`, or the server does not run with the `fake` provider | A generic error |
| 409 | `PAYMENT_NOT_PAYABLE` | This payment is not waiting any more (already paid, declined or expired) | Reload the item: it says what happened |

**Paging and sorting:** not a list.

## What the frontend must build

- **Screens:** the cart, the address and quote step, the payment page, the "paid" page.
- **States:** loading, empty, error (with a retry), success; empty cart, a line that cannot be bought, a part that cannot be shipped, quote expired, payment being checked, payment declined.
- **Translation keys** (every language of the app: landing and partner-dash fr, en, ar;
  admin-dash fr, en): one text per error code of this feature (`CART_LINE_LIMIT_REACHED`, `CART_NOT_ENOUGH_STOCK`, `CART_PRODUCT_NOT_FOR_SALE`, `CHECKOUT_CART_NOT_READY`, `CHECKOUT_QUOTE_EXPIRED`, `CHECKOUT_QUOTE_STALE`, `PAYMENT_NOT_PAYABLE`, `PAYMENT_UNAVAILABLE`, `SHIPPING_UNAVAILABLE`), and the texts of the
  screens, including one text per line status, adjustment reason and `problem` (`NO_CUSTOMS_DATA`: "This product cannot be sent outside Morocco yet"). Suggested names: `CART.ERROR.<CODE>` and `CART.<KEY>`.
- **Rules to respect:** say before paying that a parcel sent abroad may cost duties and taxes on delivery (`dutiesPaidByRecipient`); say that several parcels will arrive; never compute a total in the app: show the server's.

## What changed for existing screens

Since P2.2 (2026-12-29), a quote to an address abroad may have a new `problem`, `NO_CUSTOMS_DATA`, on the group and on the
products concerned. Without its text in the three languages the page shows a raw key: put it online before this version of the API.
