# Orders I receive

> For: partner-dash (artisans). Added 2026-12-25 (P1.0), last changed 2026-12-29 (P2.2).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

A paid order must be shipped before `shipBy`, 5 days after the payment. One click books the carrier, which
collects the parcel at the artisan's pick-up address, and gives a label to print. An artisan who cannot
send it cancels, and the client gets everything back.

**Screens that need it:** orders to ship, one order, label, commercial invoice.

## The flow

1. "To ship" → [`GET /api/artisan/orders`](#get-apiartisanorders) with `status=TO_SHIP` → the most urgent first.
   Still not shipped 24 hours before `shipBy` → one reminder, in the bell and by email.
2. One order → [`GET /api/artisan/orders/{id}`](#get-apiartisanordersid).
3. They pack it and ship → [`POST /api/artisan/orders/{id}/ship`](#post-apiartisanordersidship) → `SHIPPED`, with its tracking number and pick-up day.
4. They print the label → [`GET /api/artisan/orders/{id}/label`](#get-apiartisanordersidlabel) → stick it on the parcel.
   A parcel that leaves Morocco (`shipping.international` is `true`) also has a commercial invoice, the paper that tells customs what
   is inside and what it is worth → [`GET /api/artisan/orders/{id}/commercial-invoice`](#get-apiartisanordersidcommercial-invoice) → put it with the parcel.
5. `409 ORDER_NO_PICKUP_ADDRESS` → send them to their profile ([artisan-profile.md](artisan-profile.md)).
6. They cannot send it → [`POST /api/artisan/orders/{id}/cancel`](#post-apiartisanordersidcancel), with a reason.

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

## After the deadline

An order not shipped by `shipBy` is cancelled by the server within the hour, and the client gets everything back.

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
| `client` | object | yes | Who bought it |
| `client.id` | string | no | The client's profile id: use it to write to them |
| `client.userId` | string | yes | Always `null` for the artisan |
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
| `commissionPercent` | number | yes | MarocSphere's share, in percent |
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
| `tracking.pickupDate` | string (`yyyy-MM-dd`) | yes | The day the carrier collects it |
| `refundedAmount` | integer | no | Given back so far, in centimes |
| `cancellationReason` | string | yes | Why it was cancelled |
| `cancelledBy` | string | yes | `CLIENT`, `ARTISAN`, `ADMIN` or `SYSTEM` |
| `clientSecret` | string | yes | Always `null` for the artisan |
| `statusHistory[]` | array of objects | yes | Always `null` for the artisan |
| `statusHistory[].from` | string | yes | The status before; `null` for the first entry. One of `AWAITING_PAYMENT`, `TO_SHIP`, `SHIPPED`, `DELIVERED`, `DELIVERY_FAILED`, `RETURNED`, `CANCELLED` |
| `statusHistory[].to` | string | no | The status after. One of `AWAITING_PAYMENT`, `TO_SHIP`, `SHIPPED`, `DELIVERED`, `DELIVERY_FAILED`, `RETURNED`, `CANCELLED` |
| `statusHistory[].at` | string (UTC time) | no | When |
| `statusHistory[].byUserId` | string | yes | The account that did it; `null` for the system |
| `statusHistory[].byRole` | string | no | Their role, or `SYSTEM` |
| `statusHistory[].reason` | string | yes | The reason given |
| `refunds[]` | array of objects | yes | Always `null` for the artisan |
| `refunds[].amount` | integer | no | Given back, in centimes |
| `refunds[].reason` | string | yes | Why |
| `refunds[].at` | string (UTC time) | no | When |
| `refunds[].byUserId` | string | yes | The account that did it; `null` for the system |
| `refunds[].atProvider` | boolean | no | `true` when it was made in Stripe's dashboard |
| `paymentId` | string | yes | Always `null` for the artisan |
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
  "client": {
    "id": "6b2e445f30a1b2a0d4b9fdd4",
    "userId": "6b2e445f30a1b2a0d4b9fdd3",
    "firstName": "Amina",
    "lastName": "Tazi"
  },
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
  "commissionPercent": 5,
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
    "pickupDate": "2026-12-26"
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
| [`GET /api/artisan/orders`](#get-apiartisanorders) | The orders of my products, once paid. |
| [`GET /api/artisan/orders/{id}`](#get-apiartisanordersid) | One order. |
| [`POST /api/artisan/orders/{id}/ship`](#post-apiartisanordersidship) | Books the parcel with the carrier. |
| [`GET /api/artisan/orders/{id}/label`](#get-apiartisanordersidlabel) | The label to print, as a PDF file. |
| [`GET /api/artisan/orders/{id}/commercial-invoice`](#get-apiartisanordersidcommercial-invoice) | The commercial invoice of a parcel sent abroad, as a PDF file. |
| [`POST /api/artisan/orders/{id}/cancel`](#post-apiartisanordersidcancel) | Cancels an order I cannot send. |

### `GET /api/artisan/orders`

The orders of my products, once paid.

| | |
|---|---|
| Who may call it | A signed-in `ARTISAN`, for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Query parameters**

| Name | Type | Required | Default | Allowed values / limits | Meaning |
|---|---|---|---|---|---|
| `status` | string (one of) | no | none | see [statuses](#statuses); `AWAITING_PAYMENT` finds nothing | One status |
| `page` | integer | no | 1 | ≥ 1 | Page number |
| `limit` | integer | no | 20 | 1 to 100 | Entries per page |

**Example request**

```http
GET /api/artisan/orders?status=TO_SHIP&limit=1 HTTP/1.1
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
      "id": "6b2e446730a1b2a0d4b9fe25",
      "reference": "MS-O-DRMCR7",
      "status": "TO_SHIP",
      "shipBy": "2026-12-30T10:24:40.165Z",
      "itemsSubtotal": 70000,
      "client": {
        "id": "6b2e445f30a1b2a0d4b9fdd4",
        "userId": "6b2e445f30a1b2a0d4b9fdd3",
        "firstName": "Amina",
        "lastName": "Tazi"
      },
      "…": "the other fields, as above"
    }
  ],
  "meta": { "total": 1, "page": 1, "limit": 1, "pages": 1 }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | `page` is below 1, or `limit` is not 1 to 100 | A bug in the app: show a generic error |
| 400 | `REQUEST_MALFORMED` | A query parameter has the wrong type or an unknown value | A generic error: it is a bug in the app |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |

**Paging and sorting:** paged; newest first, or the nearest `shipBy` first with `status=TO_SHIP`.

### `GET /api/artisan/orders/{id}`

One order.

| | |
|---|---|
| Who may call it | A signed-in `ARTISAN`, for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The order |

**Example request**

```http
GET /api/artisan/orders/6b2e446730a1b2a0d4b9fe25 HTTP/1.1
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
      "pickupDate": "2026-12-26"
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
| 404 | `NOT_FOUND` | No such order of mine, or it is not paid yet | "Not found", back to the orders |

**Paging and sorting:** not a list.

### `POST /api/artisan/orders/{id}/ship`

Books the parcel with the carrier. Shipping twice answers the same parcel.

| | |
|---|---|
| Who may call it | A signed-in `ARTISAN`, for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | Creates the label and the pick-up; the client is told |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The order |

**Body** (`application/json`, optional)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `parcel` | object | no | — | worked out from the products | The box, when it differs from the one worked out from the products |
| `parcel.weightGrams` | integer | yes | 1 to 70 000 | — | Weight |
| `parcel.lengthCm` | integer | yes | 1 to 300 | — | Length |
| `parcel.widthCm` | integer | yes | 1 to 300 | — | Width |
| `parcel.heightCm` | integer | yes | 1 to 300 | — | Height |

**Example request**

```http
POST /api/artisan/orders/6b2e446730a1b2a0d4b9fe25/ship HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{
  "parcel": { "weightGrams": 4200, "lengthCm": 40, "widthCm": 40, "heightCm": 35 }
}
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
    "shippedAt": "2026-12-25T10:24:40.432Z",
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
      "pickupDate": "2026-12-26"
    },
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
| 404 | `NOT_FOUND` | No such order of mine, or it is not paid yet | "Not found", back to the orders |
| 409 | `ORDER_NO_PICKUP_ADDRESS` | The artisan has no pick-up address | A link to the profile |
| 409 | `ORDER_INVALID_STATUS` | Not `TO_SHIP`: cancelled meanwhile, or already delivered | Reload the order |
| 409 | `CONFLICT` | It was changed at the same moment elsewhere | Reload it, then let the person try again |
| 503 | `SHIPPING_UNAVAILABLE` | The carrier did not answer: nothing changed | "Try again in a moment" |

**Paging and sorting:** not a list.

### `GET /api/artisan/orders/{id}/label`

The label to print, as a PDF file.

| | |
|---|---|
| Who may call it | A signed-in `ARTISAN`, for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The order |

**Example request**

```http
GET /api/artisan/orders/6b2e446730a1b2a0d4b9fe25/label HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`** The answer is the PDF itself (`Content-Type: application/pdf`, shown in the browser, file name
`label-<reference>.pdf`), not JSON. Errors are JSON as usual.

```js
const res = await fetch(`${API}/api/artisan/orders/${id}/label`, { credentials: 'include' });
window.open(URL.createObjectURL(await res.blob()));
```

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | null | yes | Always `null` |

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such order of mine, not shipped yet, or the label is no longer kept (90 days) | Offer the label only once the order is shipped |

Example, `404 NOT_FOUND`:

```json
{
  "success": false,
  "requestId": "5b9724d9-77c9-4ba7-b419-408ba6a96918",
  "error": { "code": "NOT_FOUND", "message": "Not shipped yet: no label", "statusCode": 404 }
}
```

**Paging and sorting:** not a list.

### `GET /api/artisan/orders/{id}/commercial-invoice`

The commercial invoice of a parcel that leaves Morocco, to print and put with it, as a PDF file. It lists each product as it was
ordered: its customs description, HS code, material, country of origin, quantity, value and weight.

| | |
|---|---|
| Who may call it | A signed-in `ARTISAN`, for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The order |

**Example request**

```http
GET /api/artisan/orders/6b2e446730a1b2a0d4b9fe25/commercial-invoice HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`** The answer is the PDF itself (`Content-Type: application/pdf`, shown in the browser, file name
`commercial-invoice-<reference>.pdf`), not JSON. Errors are JSON as usual. Until DHL is connected it is a sample, marked "not for customs".

```js
const res = await fetch(`${API}/api/artisan/orders/${id}/commercial-invoice`, { credentials: 'include' });
window.open(URL.createObjectURL(await res.blob()));
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such order of mine, not shipped yet, a parcel that stays in Morocco, shipped before 2026-12-29, or no longer kept (90 days) | Offer it only when the order is shipped and `shipping.international` is `true` |

Example, `404 NOT_FOUND`:

```json
{
  "success": false,
  "requestId": "5b9724d9-77c9-4ba7-b419-408ba6a96918",
  "error": { "code": "NOT_FOUND", "message": "Not shipped yet: no commercial invoice", "statusCode": 404 }
}
```

**Paging and sorting:** not a list.

### `POST /api/artisan/orders/{id}/cancel`

Cancels an order I cannot send.

| | |
|---|---|
| Who may call it | A signed-in `ARTISAN`, for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | The client gets everything back and is told, with the reason; the stock goes back |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The order |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `reason` | string | yes | ≤ 500 characters | — | Why: the client reads it |

**Example request**

```http
POST /api/artisan/orders/6b2e446730a1b2a0d4b9fe26/cancel HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{ "reason": "La pièce a été abîmée à l’atelier." }
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [an order](#an-order) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446730a1b2a0d4b9fe26",
    "reference": "MS-O-8MZ4X7",
    "status": "CANCELLED",
    "paymentStatus": "REFUNDED",
    "refundedAmount": 169000,
    "cancellationReason": "La pièce a été abîmée à l’atelier.",
    "cancelledBy": "ARTISAN",
    "…": "the other fields, as above"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value has the wrong type | A generic error: it is a bug in the app |
| 400 | `VALIDATION_ERROR` | `reason` is missing or too long | Show each message under its field |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such order of mine, or it is not paid yet | "Not found", back to the orders |
| 409 | `ORDER_INVALID_STATUS` | Not `TO_SHIP`: already shipped, or already over | Reload the order |
| 409 | `CONFLICT` | It was changed at the same moment elsewhere | Reload it, then let the person try again |
| 503 | `PAYMENT_UNAVAILABLE` | The payment service did not answer: nothing changed | "Try again in a moment" |

**Paging and sorting:** not a list.

## What the frontend must build

- **Screens:** the list to ship with the time left, one order with "ship", "print the label", "print the commercial invoice" (a shipped order with `shipping.international`) and "cancel".
- **States:** loading, empty, error (with a retry), success; nothing to ship, no pick-up address.
- **Translation keys** (every language of the app: landing and partner-dash fr, en, ar;
  admin-dash fr, en): one text per error code of this feature (`ORDER_INVALID_STATUS`, `ORDER_NO_PICKUP_ADDRESS`, `PAYMENT_UNAVAILABLE`, `SHIPPING_UNAVAILABLE`), and the texts of the
  screens, including one text per order status and tracking step. Suggested names: `ORDER.ERROR.<CODE>` and `ORDER.<KEY>`.
- **Rules to respect:** offer the box's size only when it differs from the one worked out from the products; do not show the client's address more than needed; the label and the commercial invoice hold personal data: do not store them.

## What changed for existing screens

- **2026-12-29 (P2.2):** a new file to print for an order sent abroad, the commercial invoice. No answer changes.
- **2026-12-28 (P2.6):** no answer changes. The artisan gets one reminder of an order to ship
  (`PROVIDER_ORDER_REMINDER`, [notifications.md](notifications.md)): it opens the order.
