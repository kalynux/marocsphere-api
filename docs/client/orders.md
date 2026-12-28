# My orders

> For: the landing site (clients). Added 2026-12-25 (P1.0), last changed 2026-12-28 (P2.7).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

After a checkout ([cart-and-checkout.md](cart-and-checkout.md)) the client has one order per artisan. The
artisan ships it within 5 days, and the client follows the parcel. They can cancel for a full refund
until it is shipped. There are no returns; a damaged or lost parcel is refunded by support.

**Screens that need it:** "my orders", one order.

## The flow

1. "My orders" → [`GET /api/client/orders`](#get-apiclientorders).
2. One order → [`GET /api/client/orders/{id}`](#get-apiclientordersid) → what was bought, where it goes, the parcel's journey.
3. Still `AWAITING_PAYMENT` → a "Pay" button to the payment page of its checkout (`checkoutId`), before `paymentDueBy`.
4. They cancel → [`POST /api/client/orders/{id}/cancel`](#post-apiclientordersidcancel) → "Cancelled and refunded".
5. `DELIVERED` → "Review this artisan", or "Change my review" when there is one: `GET /api/client/reviews?targetType=ARTISAN&targetId=<artisan.id>` tells which ([reviews.md](reviews.md)). A problem with the parcel → contact support ([support-chat.md](support-chat.md)).

## Statuses

| `status` | Meaning |
|---|---|
| `AWAITING_PAYMENT` | Checked out, not paid yet; the artisan does not see it |
| `TO_SHIP` | Paid: the artisan ships it before `shipBy` (5 days) |
| `SHIPPED` | With the carrier |
| `DELIVERED` | Delivered (final) |
| `DELIVERY_FAILED` | The carrier reports a problem; it may still be delivered or come back |
| `RETURNED` | Back with the artisan (final); support contacts the client |
| `CANCELLED` | Not paid, or cancelled before shipping (final); what was paid is refunded |

`tracking.status` and `tracking.events[].status` follow the parcel: `LABEL_CREATED`, `PICKED_UP`,
`IN_TRANSIT`, `OUT_FOR_DELIVERY`, `DELIVERED`, `EXCEPTION`, `RETURNED`. The server asks the carrier every
2 hours. Until DHL is connected the carrier is a stand-in: nothing is really shipped.

## An order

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
| `status` | string | no | Where the order stands ([statuses](#statuses)). One of `AWAITING_PAYMENT`, `TO_SHIP`, `SHIPPED`, `DELIVERED`, `DELIVERY_FAILED`, `RETURNED`, `CANCELLED` |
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
  "status": "SHIPPED",
  "paymentStatus": "PAID",
  "paymentDueBy": "2026-12-25T10:54:39.961Z",
  "paidAt": "2026-12-25T10:24:40.165Z",
  "shipBy": "2026-12-30T10:24:40.165Z",
  "shippedAt": "2026-12-25T10:24:40.432Z",
  "deliveredAt": null,
  "tracking": {
    "carrier": "fake",
    "service": "EXPRESS_WORLDWIDE",
    "trackingNumber": "FAKE-1798194280-DW666B2",
    "status": "LABEL_CREATED",
    "events": [
      {
        "status": "LABEL_CREATED",
        "at": "2026-12-25T10:24:40.405Z",
        "description": "Label created",
        "location": null
      }
    ],
    "pickupDate": null
  },
  "refundedAmount": 0,
  "cancellationReason": null,
  "cancelledBy": null,
  "clientSecret": null,
  "statusHistory": null,
  "refunds": null,
  "paymentId": null,
  "createdAt": "2026-12-25T10:24:39.992Z",
  "updatedAt": "2026-12-25T10:24:40.432Z"
}
```

## Endpoints

| Endpoint | What it does |
|---|---|
| [`GET /api/client/orders`](#get-apiclientorders) | My orders, newest first. |
| [`GET /api/client/orders/{id}`](#get-apiclientordersid) | One of my orders, with its parcel. |
| [`POST /api/client/orders/{id}/cancel`](#post-apiclientordersidcancel) | Cancels an order that is paid and not shipped yet. |

### `GET /api/client/orders`

My orders, newest first.

| | |
|---|---|
| Who may call it | A signed-in `CLIENT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Query parameters**

| Name | Type | Required | Default | Allowed values / limits | Meaning |
|---|---|---|---|---|---|
| `status` | string (one of) | no | none | see [statuses](#statuses) | One status |
| `page` | integer | no | 1 | ≥ 1 | Page number |
| `limit` | integer | no | 20 | 1 to 100 | Entries per page |

**Example request**

```http
GET /api/client/orders?limit=1 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[]` | object | no | One entry of the list: [an order](#an-order) |
| `meta` | object | no | Paging: `total`, `page`, `limit`, `pages` ([basics.md](basics.md)) |

```json
{
  "success": true,
  "data": [
    {
      "id": "6b2e446730a1b2a0d4b9fe26",
      "reference": "MS-O-8MZ4X7",
      "status": "TO_SHIP",
      "paymentStatus": "PAID",
      "total": 169000,
      "createdAt": "2026-12-25T10:24:40.008Z",
      "…": "the other fields, as above"
    }
  ],
  "meta": { "total": 2, "page": 1, "limit": 1, "pages": 2 }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | `page` is below 1, or `limit` is not 1 to 100 | A bug in the app: show a generic error |
| 400 | `REQUEST_MALFORMED` | A query parameter has the wrong type or an unknown value | A generic error: it is a bug in the app |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |

**Paging and sorting:** paged with `page` and `limit`; newest first.

### `GET /api/client/orders/{id}`

One of my orders, with its parcel.

| | |
|---|---|
| Who may call it | A signed-in `CLIENT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The order |

**Example request**

```http
GET /api/client/orders/6b2e446730a1b2a0d4b9fe25 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [an order](#an-order) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446730a1b2a0d4b9fe25",
    "reference": "MS-O-DRMCR7",
    "status": "SHIPPED",
    "shipping": { "carrier": "fake", "service": "EXPRESS_WORLDWIDE", "estimatedDays": 5, "international": true },
    "tracking": {
      "carrier": "fake",
      "service": "EXPRESS_WORLDWIDE",
      "trackingNumber": "FAKE-1798194280-DW666B2",
      "status": "LABEL_CREATED",
      "events": [
        {
          "status": "LABEL_CREATED",
          "at": "2026-12-25T10:24:40.405Z",
          "description": "Label created",
          "location": null
        }
      ],
      "pickupDate": null
    },
    "…": "the other fields, as above"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such order of mine | "Not found", back to my orders |

**Paging and sorting:** not a list.

### `POST /api/client/orders/{id}/cancel`

Cancels an order that is paid and not shipped yet.

| | |
|---|---|
| Who may call it | A signed-in `CLIENT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | Refunds everything paid for this order; the stock goes back; the artisan is told |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The order |

**Body** (`application/json`, optional)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `reason` | string | no | ≤ 500 characters | none | Why |

**Example request**

```http
POST /api/client/orders/6b2e446a30a1b2a0d4b9fe34/cancel HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{ "reason": "Je me suis trompée de taille." }
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [an order](#an-order) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446a30a1b2a0d4b9fe34",
    "reference": "MS-O-848DAJ",
    "status": "CANCELLED",
    "paymentStatus": "REFUNDED",
    "refundedAmount": 100000,
    "cancellationReason": "Je me suis trompée de taille.",
    "cancelledBy": "CLIENT",
    "…": "the other fields, as above"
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
| 404 | `NOT_FOUND` | No such order of mine | "Not found", back to my orders |
| 409 | `ORDER_INVALID_STATUS` | Not `TO_SHIP`: not paid, already shipped or already over | Reload the order |
| 409 | `CONFLICT` | It was changed at the same moment elsewhere | Reload it, then let the person try again |
| 503 | `PAYMENT_UNAVAILABLE` | The payment service did not answer: nothing changed | "Try again in a moment" |

Example, `409 ORDER_INVALID_STATUS`:

```json
{
  "success": false,
  "requestId": "6ebb3212-858c-4684-9cf9-edcbf565d8c4",
  "error": {
    "code": "ORDER_INVALID_STATUS",
    "message": "The order is SHIPPED: it cannot do this now",
    "statusCode": 409
  }
}
```

**Paging and sorting:** not a list.

## What the frontend must build

- **Screens:** the list, one order with the parcel's journey and the cancel action, and once it is `DELIVERED` "Review this
  artisan" ([reviews.md](reviews.md)), unless `artisan.firstName` is `null` (account closed).
- **States:** loading, empty, error (with a retry), success; no order yet, waiting for payment, waiting for shipping.
- **Translation keys** (every language of the app: landing and partner-dash fr, en, ar;
  admin-dash fr, en): one text per error code of this feature (`ORDER_INVALID_STATUS`, `PAYMENT_UNAVAILABLE`), and the texts of the
  screens, including one text per order status, payment status and tracking step. Suggested names: `ORDER.ERROR.<CODE>` and `ORDER.<KEY>`.
- **Rules to respect:** offer "cancel" only while the order is `TO_SHIP`; an order carries copies made at checkout: never replace them with the product's current name or price.

## What changed for existing screens

The API of the orders did not change. To build: "Review this artisan" on a delivered order.
