# Managing orders and parcels

> For: admin-dash (staff). Added 2026-12-25 (P1.0), last changed 2026-12-25 (P1.0).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

Staff find any order, follow its parcel, cancel it before it is shipped, or give money back when a parcel is
damaged or lost. There are no returns.

**Screens that need it:** order list, one order, parcel list, one parcel.

## The flow

1. The list → [`GET /api/admin/orders`](#get-apiadminorders); one opens → [`GET /api/admin/orders/{id}`](#get-apiadminordersid).
2. Not shipped yet and it must stop → [`POST /api/admin/orders/{id}/cancel`](#post-apiadminordersidcancel).
3. Damaged or lost → [`POST /api/admin/orders/{id}/refund`](#post-apiadminordersidrefund), with an amount and a reason.
4. The parcels → [`GET /api/admin/shipments`](#get-apiadminshipments); one → [`GET /api/admin/shipments/{id}`](#get-apiadminshipmentsid); "Ask the carrier now" → [`POST /api/admin/shipments/{id}/refresh`](#post-apiadminshipmentsidrefresh).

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
| `client` | object | no | Who bought it |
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
| `commissionPercent` | number | no | MarocSphere's share, in percent, fixed at checkout |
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
| `clientSecret` | string | yes | Always `null` for staff |
| `statusHistory[]` | array of objects | no | Every change of status, oldest first |
| `statusHistory[].from` | string | yes | The status before; `null` for the first entry. One of `AWAITING_PAYMENT`, `TO_SHIP`, `SHIPPED`, `DELIVERED`, `DELIVERY_FAILED`, `RETURNED`, `CANCELLED` |
| `statusHistory[].to` | string | no | The status after. One of `AWAITING_PAYMENT`, `TO_SHIP`, `SHIPPED`, `DELIVERED`, `DELIVERY_FAILED`, `RETURNED`, `CANCELLED` |
| `statusHistory[].at` | string (UTC time) | no | When |
| `statusHistory[].byUserId` | string | yes | The account that did it; `null` for the system |
| `statusHistory[].byRole` | string | no | Their role, or `SYSTEM` |
| `statusHistory[].reason` | string | yes | The reason given |
| `refunds[]` | array of objects | no | Every refund |
| `refunds[].amount` | integer | no | Given back, in centimes |
| `refunds[].reason` | string | yes | Why |
| `refunds[].at` | string (UTC time) | no | When |
| `refunds[].byUserId` | string | yes | The account that did it; `null` for the system |
| `refunds[].atProvider` | boolean | no | `true` when it was made in Stripe's dashboard |
| `paymentId` | string | yes | The payment's id |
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
  "statusHistory": [
    {
      "from": null,
      "to": "AWAITING_PAYMENT",
      "at": "2026-12-25T10:24:39.961Z",
      "byUserId": "6b2e445f30a1b2a0d4b9fdd3",
      "byRole": "CLIENT",
      "reason": null
    },
    {
      "from": "AWAITING_PAYMENT",
      "to": "TO_SHIP",
      "at": "2026-12-25T10:24:40.166Z",
      "byUserId": null,
      "byRole": "SYSTEM",
      "reason": null
    },
    {
      "from": "TO_SHIP",
      "to": "SHIPPED",
      "at": "2026-12-25T10:24:40.432Z",
      "byUserId": "5eed00010000000000000006",
      "byRole": "ARTISAN",
      "reason": null
    }
  ],
  "refunds": [],
  "paymentId": "6b2e446830a1b2a0d4b9fe27",
  "createdAt": "2026-12-25T10:24:39.992Z",
  "updatedAt": "2026-12-25T10:24:40.432Z"
}
```

## A parcel

Only the places: the full address is on the order.

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | Its id |
| `orderId` | string | no | The order |
| `orderReference` | string | no | The order's number |
| `carrier` | string | no | The carrier: `fake` until DHL is connected |
| `service` | string | no | The carrier's service |
| `trackingNumber` | string | no | The number to follow the parcel |
| `status` | string | no | Where the parcel is. One of `LABEL_CREATED`, `PICKED_UP`, `IN_TRANSIT`, `OUT_FOR_DELIVERY`, `DELIVERED`, `EXCEPTION`, `RETURNED` |
| `events[]` | array of objects | no | Its journey, oldest first |
| `events[].status` | string | no | The step. One of `LABEL_CREATED`, `PICKED_UP`, `IN_TRANSIT`, `OUT_FOR_DELIVERY`, `DELIVERED`, `EXCEPTION`, `RETURNED` |
| `events[].at` | string (UTC time) | no | When |
| `events[].description` | string | no | The carrier's words, in English: prefer a text for `status` |
| `events[].location` | string | yes | Where |
| `international` | boolean | no | Sent outside Morocco |
| `parcel` | object | no | The box |
| `parcel.weightGrams` | integer | no | Weight |
| `parcel.lengthCm` | integer | no | Length |
| `parcel.widthCm` | integer | no | Width |
| `parcel.heightCm` | integer | no | Height |
| `from` | object | no | Where it leaves from |
| `from.countryCode` | string | no | Country, ISO 3166 code (`MA`, `FR`) |
| `from.city` | string | no | City |
| `from.postalCode` | string | yes | Postal code |
| `to` | object | no | Where it goes |
| `to.countryCode` | string | no | Country, ISO 3166 code (`MA`, `FR`) |
| `to.city` | string | no | City |
| `to.postalCode` | string | yes | Postal code |
| `pickupReference` | string | yes | The carrier's number for the collection |
| `pickupDate` | string (`yyyy-MM-dd`) | yes | The day the carrier collects it |
| `lastPolledAt` | string (UTC time) | yes | When the carrier was last asked |
| `deliveredAt` | string (UTC time) | yes | When it was delivered |
| `createdAt` | string (UTC time) | no | When it was created |

```json
{
  "id": "6b2e446830a1b2a0d4b9fe2d",
  "orderId": "6b2e446730a1b2a0d4b9fe25",
  "orderReference": "MS-O-DRMCR7",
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
  "international": true,
  "parcel": { "weightGrams": 4200, "lengthCm": 40, "widthCm": 40, "heightCm": 35 },
  "from": { "countryCode": "MA", "city": "Safi", "postalCode": "46000" },
  "to": { "countryCode": "FR", "city": "Lyon", "postalCode": "69003" },
  "pickupReference": "FAKE-PU-1798194280",
  "pickupDate": "2026-12-26",
  "lastPolledAt": null,
  "deliveredAt": null,
  "createdAt": "2026-12-25T10:24:40.415Z"
}
```

## Endpoints

| Endpoint | What it does |
|---|---|
| [`GET /api/admin/orders`](#get-apiadminorders) | The orders, newest first. |
| [`GET /api/admin/orders/{id}`](#get-apiadminordersid) | One order. |
| [`POST /api/admin/orders/{id}/cancel`](#post-apiadminordersidcancel) | Cancels an order that is paid and not shipped yet. |
| [`POST /api/admin/orders/{id}/refund`](#post-apiadminordersidrefund) | Gives money back on an order that left, or on a cancelled one with money left. |
| [`GET /api/admin/shipments`](#get-apiadminshipments) | The parcels, newest first. |
| [`GET /api/admin/shipments/{id}`](#get-apiadminshipmentsid) | One parcel. |
| [`POST /api/admin/shipments/{id}/refresh`](#post-apiadminshipmentsidrefresh) | Asks the carrier now where the parcel is (the server does it every 2 hours). |

### `GET /api/admin/orders`

The orders, newest first.

| | |
|---|---|
| Who may call it | Staff with the permission `ORDERS_VIEW` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Query parameters**

| Name | Type | Required | Default | Allowed values / limits | Meaning |
|---|---|---|---|---|---|
| `status` | string (one of) | no | none | see [statuses](#statuses) | One status |
| `clientId` | string | no | none | a valid id (24 hexadecimal characters) | One client |
| `artisanId` | string | no | none | a valid id (24 hexadecimal characters) | One artisan |
| `checkoutId` | string | no | none | a valid id (24 hexadecimal characters) | The orders paid together |
| `reference` | string | no | none | the whole number, any case | One order by its number |
| `page` | integer | no | 1 | ≥ 1 | Page number |
| `limit` | integer | no | 20 | 1 to 100 | Entries per page |

**Example request**

```http
GET /api/admin/orders?status=SHIPPED&limit=1 HTTP/1.1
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
      "status": "SHIPPED",
      "paymentStatus": "PAID",
      "total": 175000,
      "createdAt": "2026-12-25T10:24:39.992Z",
      "…": "the other fields, as above"
    }
  ],
  "meta": { "total": 1, "page": 1, "limit": 1, "pages": 1 }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `REQUEST_MALFORMED` | A query parameter has the wrong type or an unknown value | A generic error: it is a bug in the app |
| 400 | `VALIDATION_ERROR` | A filter or the paging is wrong: `details.fields` names it | A bug in the app: show a generic error |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |

**Paging and sorting:** paged with `page` and `limit`; newest first.

### `GET /api/admin/orders/{id}`

One order.

| | |
|---|---|
| Who may call it | Staff with the permission `ORDERS_VIEW` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The order |

**Example request**

```http
GET /api/admin/orders/6b2e446730a1b2a0d4b9fe25 HTTP/1.1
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
    "paymentStatus": "PAID",
    "total": 175000,
    "…": "the other fields, as above"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such order | Back to the list |

**Paging and sorting:** not a list.

### `POST /api/admin/orders/{id}/cancel`

Cancels an order that is paid and not shipped yet.

| | |
|---|---|
| Who may call it | Staff with the permission `ORDERS_CANCEL` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | Refunds everything, or `refundAmount`; the stock goes back; the client and the artisan are told, with the reason |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The order |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `reason` | string | yes | not blank, ≤ 500 characters | — | Why: the client and the artisan read it |
| `refundAmount` | integer | no | ≥ 0; at most what the client paid for the order | everything paid | Give back only this, in centimes |

**Example request**

```http
POST /api/admin/orders/6b2e446a30a1b2a0d4b9fe3d/cancel HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{ "reason": "Demande du client au support." }
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [an order](#an-order) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446a30a1b2a0d4b9fe3d",
    "reference": "MS-O-BTBJ7T",
    "status": "CANCELLED",
    "paymentStatus": "REFUNDED",
    "refundedAmount": 100000,
    "cancellationReason": "Demande du client au support.",
    "cancelledBy": "ADMIN",
    "…": "the other fields, as above"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value has the wrong type | A generic error: it is a bug in the app |
| 400 | `VALIDATION_ERROR` | `reason` is missing, or `refundAmount` is more than what is left | Show each message under its field |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such order | Back to the list |
| 409 | `ORDER_INVALID_STATUS` | Not `TO_SHIP`: not paid, already shipped or over | Reload the order |
| 409 | `CONFLICT` | It was changed at the same moment elsewhere | Reload it, then let the person try again |
| 503 | `PAYMENT_UNAVAILABLE` | The payment service did not answer: nothing changed | "Try again in a moment" |

**Paging and sorting:** not a list.

### `POST /api/admin/orders/{id}/refund`

Gives money back on an order that left, or on a cancelled one with money left. The order's status does not change.

| | |
|---|---|
| Who may call it | Staff with the permission `ORDERS_REFUND` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | The client is told; the artisan's earning goes down, or their next payout does |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The order |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `amount` | integer | yes | ≥ 1; at most what is left to refund | — | Amount to give back, in centimes |
| `reason` | string | yes | not blank, ≤ 500 characters | — | Why: kept with the order |

**Example request**

```http
POST /api/admin/orders/6b2e446730a1b2a0d4b9fe25/refund HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{ "amount": 5000, "reason": "Colis arrivé abîmé." }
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
    "paymentStatus": "PARTIALLY_REFUNDED",
    "total": 175000,
    "refundedAmount": 5000,
    "refunds": [
      {
        "amount": 5000,
        "reason": "Colis arrivé abîmé.",
        "at": "2026-12-25T10:24:42.748Z",
        "byUserId": "5eed00010000000000000001",
        "atProvider": false
      }
    ],
    "…": "the other fields, as above"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value has the wrong type | A generic error: it is a bug in the app |
| 400 | `VALIDATION_ERROR` | `amount` is missing or more than what is left, or `reason` is missing | Show each message under its field |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such order | Back to the list |
| 409 | `ORDER_INVALID_STATUS` | `AWAITING_PAYMENT` or `TO_SHIP`: cancel it instead | Reload the order |
| 409 | `ORDER_NOT_REFUNDABLE` | Nothing is left to give back | Reload the order |
| 409 | `CONFLICT` | Refunded, but the order changed at the same moment | Reload it before doing anything else: the money may have been given back |
| 503 | `PAYMENT_UNAVAILABLE` | The payment service did not answer: nothing changed | "Try again in a moment" |

**Paging and sorting:** not a list.

### `GET /api/admin/shipments`

The parcels, newest first.

| | |
|---|---|
| Who may call it | Staff with the permission `ORDERS_VIEW` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Query parameters**

| Name | Type | Required | Default | Allowed values / limits | Meaning |
|---|---|---|---|---|---|
| `status` | string (one of) | no | none | `LABEL_CREATED`, `PICKED_UP`, `IN_TRANSIT`, `OUT_FOR_DELIVERY`, `DELIVERED`, `EXCEPTION`, `RETURNED` | One step |
| `trackingNumber` | string | no | none | the whole number | One parcel by its number |
| `page` | integer | no | 1 | ≥ 1 | Page number |
| `limit` | integer | no | 20 | 1 to 100 | Entries per page |

**Example request**

```http
GET /api/admin/shipments?limit=1 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[]` | object | no | One entry of the list: [a parcel](#a-parcel) |
| `meta` | object | no | Paging: `total`, `page`, `limit`, `pages` ([basics.md](basics.md)) |

```json
{
  "success": true,
  "data": [
    {
      "id": "6b2e446830a1b2a0d4b9fe2d",
      "orderId": "6b2e446730a1b2a0d4b9fe25",
      "orderReference": "MS-O-DRMCR7",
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
      "international": true,
      "parcel": { "weightGrams": 4200, "lengthCm": 40, "widthCm": 40, "heightCm": 35 },
      "from": { "countryCode": "MA", "city": "Safi", "postalCode": "46000" },
      "to": { "countryCode": "FR", "city": "Lyon", "postalCode": "69003" },
      "pickupReference": "FAKE-PU-1798194280",
      "pickupDate": "2026-12-26",
      "lastPolledAt": null,
      "deliveredAt": null,
      "createdAt": "2026-12-25T10:24:40.415Z"
    }
  ],
  "meta": { "total": 1, "page": 1, "limit": 1, "pages": 1 }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `REQUEST_MALFORMED` | A query parameter has the wrong type or an unknown value | A generic error: it is a bug in the app |
| 400 | `VALIDATION_ERROR` | A filter or the paging is wrong: `details.fields` names it | A bug in the app: show a generic error |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |

**Paging and sorting:** paged with `page` and `limit`; newest first.

### `GET /api/admin/shipments/{id}`

One parcel.

| | |
|---|---|
| Who may call it | Staff with the permission `ORDERS_VIEW` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The parcel |

**Example request**

```http
GET /api/admin/shipments/6b2e446830a1b2a0d4b9fe2d HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a parcel](#a-parcel) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446830a1b2a0d4b9fe2d",
    "orderReference": "MS-O-DRMCR7",
    "trackingNumber": "FAKE-1798194280-DW666B2",
    "status": "LABEL_CREATED",
    "…": "the other fields, as above"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such parcel | Back to the list |

**Paging and sorting:** not a list.

### `POST /api/admin/shipments/{id}/refresh`

Asks the carrier now where the parcel is (the server does it every 2 hours).

| | |
|---|---|
| Who may call it | Staff with the permission `SHIPMENTS_MANAGE` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | May move the order: delivered, problem, returned |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The parcel |

**Body:** none.

**Example request**

```http
POST /api/admin/shipments/6b2e446830a1b2a0d4b9fe2d/refresh HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a parcel](#a-parcel) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446830a1b2a0d4b9fe2d",
    "orderReference": "MS-O-DRMCR7",
    "trackingNumber": "FAKE-1798194280-DW666B2",
    "status": "PICKED_UP",
    "lastPolledAt": "2026-12-25T10:26:05.085Z",
    "…": "the other fields, as above"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such parcel | Back to the list |
| 409 | `CONFLICT` | It was changed at the same moment elsewhere | Reload it, then let the person try again |
| 503 | `SHIPPING_UNAVAILABLE` | The carrier did not answer | "Try again in a moment" |

**Paging and sorting:** not a list.

## What the frontend must build

- **Screens:** the two lists, one order with its history, refunds and parcel, the actions.
- **States:** loading, empty, error (with a retry), success; no result, not shipped yet.
- **Translation keys** (every language of the app: landing and partner-dash fr, en, ar;
  admin-dash fr, en): one text per error code of this feature (`ORDER_INVALID_STATUS`, `ORDER_NOT_REFUNDABLE`, `PAYMENT_UNAVAILABLE`, `SHIPPING_UNAVAILABLE`), and the texts of the
  screens, including one text per order status, payment status and tracking step. Suggested names: `ORDER.ERROR.<CODE>` and `ORDER.<KEY>`.
- **Rules to respect:** the most that can be given back is `total - refundedAmount`; type dirhams, send centimes; ask before each action: money moves.

## What changed for existing screens

Nothing: this document describes the API as it already is.
