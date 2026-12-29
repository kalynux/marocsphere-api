# Bookings I receive

> For: partner-dash (artisans and guides). Added 2026-12-25 (P1.0), last changed 2026-12-28 (P2.6).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

When a client books and pays, the artisan or guide has until `confirmBy` to accept (the client is charged)
or refuse (nothing is charged). They can still cancel a confirmed booking, and the client gets
everything back. After the session they say whether it took place or the client did not come. The same
addresses exist for guides, with `/api/guide` instead of `/api/artisan`.

**Screens that need it:** bookings to answer, agenda, one booking.

## The flow

1. "To answer" → [`GET /api/artisan/reservations`](#get-apiartisanreservations-and-get-apiguidereservations) with `status=AWAITING_CONFIRMATION`.
   Still not answered 12 hours before `confirmBy` (half-way when they had less than 24 hours) → one reminder, in the bell and by email.
2. One booking → [`GET /api/artisan/reservations/{id}`](#get-apiartisanreservationsid-and-get-apiguidereservationsid).
3. They accept → [`POST /api/artisan/reservations/{id}/accept`](#post-apiartisanreservationsidaccept-and-post-apiguidereservationsidaccept) → `CONFIRMED`: the client's phone number appears, and the client sees theirs. Or refuse, with a reason → [`POST /api/artisan/reservations/{id}/reject`](#post-apiartisanreservationsidreject-and-post-apiguidereservationsidreject).
4. The agenda → the same list with `status=CONFIRMED&sort=start_asc`.
5. They cannot give it → [`POST /api/artisan/reservations/{id}/cancel`](#post-apiartisanreservationsidcancel-and-post-apiguidereservationsidcancel), with a reason.
6. After the session → [`POST /api/artisan/reservations/{id}/complete`](#post-apiartisanreservationsidcomplete-and-post-apiguidereservationsidcomplete) or [`POST /api/artisan/reservations/{id}/no-show`](#post-apiartisanreservationsidno-show-and-post-apiguidereservationsidno-show). Without an answer, it is completed by itself 48 hours after the end.
7. The money follows in [earnings-and-payouts.md](earnings-and-payouts.md).

## Statuses

| `status` | Meaning |
|---|---|
| `PENDING_PAYMENT` | Booked, waiting for the payment until `paymentDueBy`; the seats are held |
| `AWAITING_CONFIRMATION` | Paid (the card is held, not charged), waiting for the artisan or guide until `confirmBy` |
| `CONFIRMED` | Accepted: the card was charged |
| `COMPLETED` | The session took place |
| `NO_SHOW` | The client did not come (not refunded) |
| `REJECTED` | The artisan or guide said no (`rejectionReason`); nothing was charged |
| `EXPIRED` | Not paid in time, card declined, or not answered in time; nothing was charged |
| `CANCELLED` | Cancelled by `cancelledBy`, with `cancellationReason` and `refundAmount` |

The server moves bookings by itself: every 5 minutes it expires the ones not paid or not answered in
time, and every hour it completes the confirmed ones that ended 48 hours ago.

## When to answer

`confirmBy` is 48 hours after the payment, or earlier: always at least 2 hours before the session starts.
Past it, the booking expires and nothing is charged.

## A booking

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | Its id |
| `reference` | string | no | The number people read out to each other |
| `offeringType` | string | no | What is booked; `GUIDE` is a private tour |
| `offeringId` | string | no | The product, experience or guide id |
| `status` | string | no | Where the booking stands ([statuses](#statuses)). One of `PENDING_PAYMENT`, `AWAITING_CONFIRMATION`, `CONFIRMED`, `COMPLETED`, `NO_SHOW`, `REJECTED`, `EXPIRED`, `CANCELLED` |
| `startAt` | string (UTC time) | no | Start of the session |
| `endAt` | string (UTC time) | no | End of the session |
| `timezone` | string | no | Always `Africa/Casablanca`: show the times in it |
| `participants` | integer | no | Number of people |
| `hours` | integer | yes | Length of a private tour; `null` otherwise |
| `title` | string | no | Name of the offering when it was booked |
| `unit` | string | no | `PERSON` or `HOUR` |
| `unitPrice` | integer | no | Price of one unit when it was booked, in centimes |
| `amount` | integer | no | Total, in centimes |
| `currency` | string | no | Always `MAD` |
| `commissionPercent` | number | no | MarocSphere's share, in percent, fixed when it was booked |
| `client` | object | no | Who booked |
| `client.id` | string | no | The client's profile id: use it to write to them |
| `client.firstName` | string | yes | First name; `null` once the account is closed |
| `client.lastName` | string | yes | Last name; `null` once the account is closed |
| `client.phone` | string | yes | Phone number, once the booking is `CONFIRMED` |
| `message` | string | yes | The client's message |
| `confirmBy` | string (UTC time) | yes | The artisan or guide must answer before; `null` until it is paid |
| `rejectionReason` | string | yes | Why it was refused |
| `cancellationReason` | string | yes | Why it was cancelled |
| `cancelledBy` | string | yes | `CLIENT`, `ARTISAN`, `GUIDE` or `ADMIN` |
| `refundAmount` | integer | yes | Given back, in centimes: `0` for a late cancellation without a refund, `null` when nothing was charged or refunded |
| `createdAt` | string (UTC time) | no | When it was created |
| `updatedAt` | string (UTC time) | no | When it last changed |

```json
{
  "id": "6b2e446330a1b2a0d4b9fde6",
  "reference": "MS-B-89FAZS",
  "offeringType": "WORKSHOP",
  "offeringId": "5eed00090000000000000001",
  "status": "CONFIRMED",
  "startAt": "2026-12-29T08:00:00Z",
  "endAt": "2026-12-29T10:00:00Z",
  "timezone": "Africa/Casablanca",
  "participants": 2,
  "hours": null,
  "title": "Tajine émaillé de Safi",
  "unit": "PERSON",
  "unitPrice": 45000,
  "amount": 90000,
  "currency": "MAD",
  "commissionPercent": 5,
  "client": { "id": "5eed00020000000000000001", "firstName": "Sophie", "lastName": "Martin", "phone": null },
  "message": "Nous débutons toutes les deux.",
  "confirmBy": "2026-12-27T10:24:35.527Z",
  "rejectionReason": null,
  "cancellationReason": null,
  "cancelledBy": null,
  "refundAmount": null,
  "createdAt": "2026-12-25T10:24:35.431Z",
  "updatedAt": "2026-12-25T10:24:35.681Z"
}
```

## Endpoints

| Endpoint | What it does |
|---|---|
| [`GET /api/artisan/reservations` and `GET /api/guide/reservations`](#get-apiartisanreservations-and-get-apiguidereservations) | The bookings of my offers. |
| [`GET /api/artisan/reservations/{id}` and `GET /api/guide/reservations/{id}`](#get-apiartisanreservationsid-and-get-apiguidereservationsid) | One booking of my offers. |
| [`POST /api/artisan/reservations/{id}/accept` and `POST /api/guide/reservations/{id}/accept`](#post-apiartisanreservationsidaccept-and-post-apiguidereservationsidaccept) | Accepts a booking. |
| [`POST /api/artisan/reservations/{id}/reject` and `POST /api/guide/reservations/{id}/reject`](#post-apiartisanreservationsidreject-and-post-apiguidereservationsidreject) | Refuses a booking. |
| [`POST /api/artisan/reservations/{id}/cancel` and `POST /api/guide/reservations/{id}/cancel`](#post-apiartisanreservationsidcancel-and-post-apiguidereservationsidcancel) | Cancels a confirmed booking, any time before its end. |
| [`POST /api/artisan/reservations/{id}/complete` and `POST /api/guide/reservations/{id}/complete`](#post-apiartisanreservationsidcomplete-and-post-apiguidereservationsidcomplete) | Says the session took place. |
| [`POST /api/artisan/reservations/{id}/no-show` and `POST /api/guide/reservations/{id}/no-show`](#post-apiartisanreservationsidno-show-and-post-apiguidereservationsidno-show) | Says the client did not come. |

### `GET /api/artisan/reservations` and `GET /api/guide/reservations`

The bookings of my offers.

| | |
|---|---|
| Who may call it | A signed-in `ARTISAN` (`/api/artisan/…`) or `GUIDE` (`/api/guide/…`), for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Query parameters**

| Name | Type | Required | Default | Allowed values / limits | Meaning |
|---|---|---|---|---|---|
| `status` | string (one of) | no | none | see [statuses](#statuses) | One status |
| `offeringType` | string (one of) | no | none | `WORKSHOP`, `EXPERIENCE`, `GUIDE` | One kind |
| `offeringId` | string | no | none | an id | One product, experience, or the guide's own id for the private tour |
| `sort` | string | no | `newest` | `newest`, `start_asc`, `start_desc` | Newest booking first, or by start time |
| `page` | integer | no | 1 | ≥ 1 | Page number |
| `limit` | integer | no | 20 | 1 to 100 | Entries per page |

**Example request**

```http
GET /api/artisan/reservations?status=AWAITING_CONFIRMATION&sort=start_asc&limit=1 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[]` | object | no | One entry of the list: [a booking](#a-booking) |
| `meta` | object | no | Paging: `total`, `page`, `limit`, `pages` ([basics.md](basics.md)) |

```json
{
  "success": true,
  "data": [
    {
      "id": "6b2e446330a1b2a0d4b9fde6",
      "reference": "MS-B-89FAZS",
      "status": "AWAITING_CONFIRMATION",
      "startAt": "2026-12-29T08:00:00Z",
      "title": "Tajine émaillé de Safi",
      "participants": 2,
      "amount": 90000,
      "confirmBy": "2026-12-27T10:24:35.527Z",
      "client": {
        "id": "5eed00020000000000000001",
        "firstName": "Sophie",
        "lastName": "Martin",
        "phone": null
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
| 400 | `REQUEST_MALFORMED` | A query parameter has the wrong type or an unknown value | A generic error: it is a bug in the app |
| 400 | `VALIDATION_ERROR` | `sort` is not one of the values, an id is not an id, or the paging is out of range | A bug in the app: show a generic error |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |

**Paging and sorting:** paged; see `sort`.

### `GET /api/artisan/reservations/{id}` and `GET /api/guide/reservations/{id}`

One booking of my offers.

| | |
|---|---|
| Who may call it | A signed-in `ARTISAN` (`/api/artisan/…`) or `GUIDE` (`/api/guide/…`), for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The booking |

**Example request**

```http
GET /api/artisan/reservations/6b2e446330a1b2a0d4b9fde6 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a booking](#a-booking) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446330a1b2a0d4b9fde6",
    "reference": "MS-B-89FAZS",
    "status": "CONFIRMED",
    "startAt": "2026-12-29T08:00:00Z",
    "client": { "id": "5eed00020000000000000001", "firstName": "Sophie", "lastName": "Martin", "phone": null },
    "updatedAt": "2026-12-25T10:24:35.681Z",
    "…": "the other fields, as above"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such booking of mine | "Not found", back to the bookings |

**Paging and sorting:** not a list.

### `POST /api/artisan/reservations/{id}/accept` and `POST /api/guide/reservations/{id}/accept`

Accepts a booking.

| | |
|---|---|
| Who may call it | A signed-in `ARTISAN` (`/api/artisan/…`) or `GUIDE` (`/api/guide/…`), for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | The client is charged and told |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The booking |

**Body:** none.

**Example request**

```http
POST /api/artisan/reservations/6b2e446330a1b2a0d4b9fde6/accept HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a booking](#a-booking) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446330a1b2a0d4b9fde6",
    "reference": "MS-B-89FAZS",
    "status": "CONFIRMED",
    "startAt": "2026-12-29T08:00:00Z",
    "client": { "id": "5eed00020000000000000001", "firstName": "Sophie", "lastName": "Martin", "phone": null },
    "updatedAt": "2026-12-25T10:24:35.681Z",
    "…": "the other fields, as above"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such booking of mine | "Not found", back to the bookings |
| 409 | `BOOKING_INVALID_STATUS` | Not `AWAITING_CONFIRMATION`, or `confirmBy` has passed | Reload the booking |
| 409 | `CONFLICT` | It was changed at the same moment elsewhere | Reload it, then let the person try again |
| 503 | `PAYMENT_UNAVAILABLE` | The payment service did not answer: nothing changed | "Try again in a moment" |

Example, `409 BOOKING_INVALID_STATUS`:

```json
{
  "success": false,
  "requestId": "7e83d8bf-32c8-4c9f-8cb8-305828315405",
  "error": {
    "code": "BOOKING_INVALID_STATUS",
    "message": "The booking is CONFIRMED: it cannot do this now",
    "statusCode": 409
  }
}
```

**Paging and sorting:** not a list.

### `POST /api/artisan/reservations/{id}/reject` and `POST /api/guide/reservations/{id}/reject`

Refuses a booking.

| | |
|---|---|
| Who may call it | A signed-in `ARTISAN` (`/api/artisan/…`) or `GUIDE` (`/api/guide/…`), for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | The card hold is released; the client is told, with the reason |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The booking |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `reason` | string | yes | ≤ 500 characters | — | Why: the client reads it |

**Example request**

```http
POST /api/artisan/reservations/6b2e446330a1b2a0d4b9fdec/reject HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{ "reason": "L’atelier est fermé ce jour-là." }
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a booking](#a-booking) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446330a1b2a0d4b9fdec",
    "reference": "MS-B-E42FEC",
    "status": "REJECTED",
    "rejectionReason": "L’atelier est fermé ce jour-là.",
    "updatedAt": "2026-12-25T10:24:36.026Z",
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
| 404 | `NOT_FOUND` | No such booking of mine | "Not found", back to the bookings |
| 409 | `BOOKING_INVALID_STATUS` | Not `AWAITING_CONFIRMATION` | Reload the booking |
| 409 | `CONFLICT` | It was changed at the same moment elsewhere | Reload it, then let the person try again |
| 503 | `PAYMENT_UNAVAILABLE` | The payment service did not answer: nothing changed | "Try again in a moment" |

Example, `400 VALIDATION_ERROR`:

```json
{
  "success": false,
  "requestId": "da09e5d1-4773-45de-b1fa-6eed191fd4e4",
  "error": {
    "code": "VALIDATION_ERROR",
    "message": "Validation failed",
    "statusCode": 400,
    "details": { "fields": { "reason": "Say why: the client reads it" } }
  }
}
```

**Paging and sorting:** not a list.

### `POST /api/artisan/reservations/{id}/cancel` and `POST /api/guide/reservations/{id}/cancel`

Cancels a confirmed booking, any time before its end.

| | |
|---|---|
| Who may call it | A signed-in `ARTISAN` (`/api/artisan/…`) or `GUIDE` (`/api/guide/…`), for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | The client gets everything back and is told, with the reason |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The booking |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `reason` | string | yes | ≤ 500 characters | — | Why: the client reads it |

**Example request**

```http
POST /api/guide/reservations/6b2e446430a1b2a0d4b9fdf1/cancel HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{ "reason": "Je suis souffrant." }
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a booking](#a-booking) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446430a1b2a0d4b9fdf1",
    "reference": "MS-B-G387DJ",
    "status": "CANCELLED",
    "cancellationReason": "Je suis souffrant.",
    "cancelledBy": "GUIDE",
    "refundAmount": 75000,
    "updatedAt": "2026-12-25T10:24:36.230Z",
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
| 404 | `NOT_FOUND` | No such booking of mine | "Not found", back to the bookings |
| 409 | `BOOKING_INVALID_STATUS` | Not `CONFIRMED`, or the session is over | Reload the booking |
| 409 | `CONFLICT` | It was changed at the same moment elsewhere | Reload it, then let the person try again |
| 503 | `PAYMENT_UNAVAILABLE` | The payment service did not answer: nothing changed | "Try again in a moment" |

**Paging and sorting:** not a list.

### `POST /api/artisan/reservations/{id}/complete` and `POST /api/guide/reservations/{id}/complete`

Says the session took place.

| | |
|---|---|
| Who may call it | A signed-in `ARTISAN` (`/api/artisan/…`) or `GUIDE` (`/api/guide/…`), for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | The earning is recorded; the client is invited to write a review |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The booking |

**Body:** none.

**Example request**

```http
POST /api/guide/reservations/6b2e446430a1b2a0d4b9fdf8/complete HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a booking](#a-booking) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446430a1b2a0d4b9fdf8",
    "reference": "MS-B-PJTQQX",
    "status": "COMPLETED",
    "updatedAt": "2026-12-25T10:24:38.097Z",
    "…": "the other fields, as above"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such booking of mine | "Not found", back to the bookings |
| 409 | `BOOKING_INVALID_STATUS` | Not `CONFIRMED`, or the session has not ended yet | Reload the booking |
| 409 | `CONFLICT` | It was changed at the same moment elsewhere | Reload it, then let the person try again |

Example, `409 BOOKING_INVALID_STATUS`:

```json
{
  "success": false,
  "requestId": "b1f760d8-616f-44a8-9f95-adae34aaa340",
  "error": {
    "code": "BOOKING_INVALID_STATUS",
    "message": "The session has not ended yet",
    "statusCode": 409
  }
}
```

**Paging and sorting:** not a list.

### `POST /api/artisan/reservations/{id}/no-show` and `POST /api/guide/reservations/{id}/no-show`

Says the client did not come.

| | |
|---|---|
| Who may call it | A signed-in `ARTISAN` (`/api/artisan/…`) or `GUIDE` (`/api/guide/…`), for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | Nothing is refunded; the earning is recorded |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The booking |

**Body:** none.

**Example request**

```http
POST /api/guide/reservations/6b2e446430a1b2a0d4b9fdfd/no-show HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a booking](#a-booking) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446430a1b2a0d4b9fdfd",
    "reference": "MS-B-6895BA",
    "status": "NO_SHOW",
    "updatedAt": "2026-12-25T10:24:38.154Z",
    "…": "the other fields, as above"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such booking of mine | "Not found", back to the bookings |
| 409 | `BOOKING_INVALID_STATUS` | Not `CONFIRMED`, or the session has not ended yet | Reload the booking |
| 409 | `CONFLICT` | It was changed at the same moment elsewhere | Reload it, then let the person try again |

**Paging and sorting:** not a list.

## What the frontend must build

- **Screens:** the list to answer with the time left, the agenda, one booking with its actions.
- **States:** loading, empty, error (with a retry), success; nothing to answer, no booking yet.
- **Translation keys** (every language of the app: landing and partner-dash fr, en, ar;
  admin-dash fr, en): one text per error code of this feature (`BOOKING_INVALID_STATUS`, `PAYMENT_UNAVAILABLE`), and the texts of the
  screens, including one text per status. Suggested names: `BOOKING.ERROR.<CODE>` and `BOOKING.<KEY>`.
- **Rules to respect:** offer "accept" and "refuse" only while `AWAITING_CONFIRMATION`, "cancel" while `CONFIRMED` before the end, "completed" and "did not come" after it; ask before each; show times in `timezone`.

## What changed for existing screens

- **2026-12-28 (P2.6):** no answer changes. The artisan or guide gets one reminder of a booking to answer
  (`PROVIDER_BOOKING_REMINDER`, [notifications.md](notifications.md)). Once a booking is confirmed, the client now reads
  the phone number of their account: say so where they accept, and where they type that number.
