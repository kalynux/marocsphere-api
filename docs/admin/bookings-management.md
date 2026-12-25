# Managing bookings

> For: admin-dash (staff). Added 2026-12-25 (P1.0), last changed 2026-12-25 (P1.0).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

Staff find any booking, see its history and payment, cancel an active one (the client gets everything back),
or give money back on a closed one.

**Screens that need it:** booking list, one booking.

## The flow

1. The list → [`GET /api/admin/reservations`](#get-apiadminreservations) with its filters; a client on the phone gives the `reference`.
2. One opens → [`GET /api/admin/reservations/{id}`](#get-apiadminreservationsid).
3. It must not take place → [`POST /api/admin/reservations/{id}/cancel`](#post-apiadminreservationsidcancel), with a reason.
4. A complaint after the session → [`POST /api/admin/reservations/{id}/refund`](#post-apiadminreservationsidrefund), with an amount and a reason.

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
| `snapshot` | object | no | The offering as it was when booked |
| `snapshot.title` | string | no | Name |
| `snapshot.unitPrice` | integer | no | Price of one unit, in centimes |
| `snapshot.unit` | string | no | `PERSON` or `HOUR` |
| `snapshot.durationMinutes` | integer | yes | Length of one session; `null` for a private tour |
| `snapshot.meetingPoint` | string | yes | Where an experience's group meets |
| `snapshot.meetingAddress` | object | yes | A workshop's full address |
| `snapshot.meetingAddress.id` | string | yes | The address's id; `null` on a pick-up or meeting address |
| `snapshot.meetingAddress.fullName` | string | yes | Who receives the parcel, or whom to ask for |
| `snapshot.meetingAddress.phone` | string | yes | Their phone number |
| `snapshot.meetingAddress.line1` | string | yes | Street and number |
| `snapshot.meetingAddress.line2` | string | yes | Second line |
| `snapshot.meetingAddress.city` | string | no | City |
| `snapshot.meetingAddress.postalCode` | string | yes | Postal code |
| `snapshot.meetingAddress.countryCode` | string | no | Country, ISO 3166 code (`MA`, `FR`) |
| `snapshot.meetingAddress.isDefault` | boolean | yes | Whether it is the default; `null` on a pick-up or meeting address |
| `snapshot.city` | string | yes | City |
| `amount` | integer | no | Total, in centimes |
| `currency` | string | no | Always `MAD` |
| `commissionPercent` | number | no | MarocSphere's share, in percent, fixed when it was booked |
| `client` | object | no | Who booked |
| `client.profileId` | string | no | Their profile id |
| `client.userId` | string | no | Their account id |
| `client.name` | string | yes | Name; `null` once the account is closed |
| `client.email` | string | yes | Email address |
| `providerType` | string | no | `ARTISAN` or `GUIDE` |
| `provider` | object | no | Who gives the session |
| `provider.profileId` | string | no | Their profile id |
| `provider.userId` | string | no | Their account id |
| `provider.name` | string | yes | Name; `null` once the account is closed |
| `provider.email` | string | yes | Email address |
| `message` | string | yes | The client's message |
| `paymentDueBy` | string (UTC time) | yes | The client must pay before |
| `confirmBy` | string (UTC time) | yes | The artisan or guide must answer before; `null` until it is paid |
| `captureBefore` | string (UTC time) | yes | The card hold ends then |
| `rejectionReason` | string | yes | Why it was refused |
| `cancellationReason` | string | yes | Why it was cancelled |
| `cancelledBy` | string | yes | `CLIENT`, `ARTISAN`, `GUIDE` or `ADMIN` |
| `refundAmount` | integer | yes | Given back, in centimes: `0` for a late cancellation without a refund, `null` when nothing was charged or refunded |
| `payment` | object | yes | The payment |
| `payment.id` | string | no | The payment's id |
| `payment.provider` | string | no | `stripe` or `fake` |
| `payment.providerIntentId` | string | yes | The payment's number at Stripe |
| `payment.status` | string | no | Status of the payment. One of `REQUIRES_PAYMENT`, `AUTHORIZED`, `CAPTURED`, `CANCELLED`, `FAILED`, `PARTIALLY_REFUNDED`, `REFUNDED` |
| `payment.amount` | integer | no | Amount, in centimes |
| `payment.amountCaptured` | integer | no | Charged so far, in centimes |
| `payment.amountRefunded` | integer | no | Given back so far, in centimes |
| `payment.captureBefore` | string (UTC time) | yes | The card hold ends then |
| `statusHistory[]` | array of objects | no | Every change of status, oldest first |
| `statusHistory[].from` | string | yes | The status before; `null` for the first entry. One of `PENDING_PAYMENT`, `AWAITING_CONFIRMATION`, `CONFIRMED`, `COMPLETED`, `NO_SHOW`, `REJECTED`, `EXPIRED`, `CANCELLED` |
| `statusHistory[].to` | string | no | The status after. One of `PENDING_PAYMENT`, `AWAITING_CONFIRMATION`, `CONFIRMED`, `COMPLETED`, `NO_SHOW`, `REJECTED`, `EXPIRED`, `CANCELLED` |
| `statusHistory[].at` | string (UTC time) | no | When |
| `statusHistory[].byUserId` | string | yes | The account that did it; `null` for the system |
| `statusHistory[].byRole` | string | no | Their role, or `SYSTEM` |
| `statusHistory[].reason` | string | yes | The reason given |
| `createdAt` | string (UTC time) | no | When it was created |
| `updatedAt` | string (UTC time) | no | When it last changed |

```json
{
  "id": "6b2e446430a1b2a0d4b9fdf8",
  "reference": "MS-B-PJTQQX",
  "offeringType": "EXPERIENCE",
  "offeringId": "5eed000a0000000000000001",
  "status": "COMPLETED",
  "startAt": "2026-12-24T08:24:37.998Z",
  "endAt": "2026-12-24T11:24:37.998Z",
  "timezone": "Africa/Casablanca",
  "participants": 1,
  "hours": null,
  "snapshot": {
    "title": "Les secrets de la médina",
    "unitPrice": 30000,
    "unit": "PERSON",
    "durationMinutes": 180,
    "meetingPoint": "Devant le café de France, place Jemaa el-Fna",
    "meetingAddress": null,
    "city": "Marrakech"
  },
  "amount": 30000,
  "currency": "MAD",
  "commissionPercent": 5,
  "client": {
    "profileId": "5eed00020000000000000001",
    "userId": "5eed00010000000000000004",
    "name": "Sophie Martin",
    "email": "client1@example.com"
  },
  "providerType": "GUIDE",
  "provider": {
    "profileId": "5eed00040000000000000001",
    "userId": "5eed00010000000000000009",
    "name": "Hassan Idrissi",
    "email": "guide1@example.com"
  },
  "message": null,
  "paymentDueBy": "2026-12-25T10:54:36.288Z",
  "confirmBy": "2026-12-27T10:24:36.344Z",
  "captureBefore": "2027-01-01T10:24:36.334Z",
  "rejectionReason": null,
  "cancellationReason": null,
  "cancelledBy": null,
  "refundAmount": null,
  "payment": {
    "id": "6b2e446430a1b2a0d4b9fdf9",
    "provider": "fake",
    "providerIntentId": "fake_pi_6b2e446430a1b2a0d4b9fdfa",
    "status": "CAPTURED",
    "amount": 30000,
    "amountCaptured": 30000,
    "amountRefunded": 0,
    "captureBefore": "2027-01-01T10:24:36.334Z"
  },
  "statusHistory": [
    {
      "from": null,
      "to": "PENDING_PAYMENT",
      "at": "2026-12-25T10:24:36.288Z",
      "byUserId": "5eed00010000000000000004",
      "byRole": "CLIENT",
      "reason": null
    },
    {
      "from": "PENDING_PAYMENT",
      "to": "AWAITING_CONFIRMATION",
      "at": "2026-12-25T10:24:36.344Z",
      "byUserId": null,
      "byRole": "SYSTEM",
      "reason": null
    },
    {
      "from": "AWAITING_CONFIRMATION",
      "to": "CONFIRMED",
      "at": "2026-12-25T10:24:36.386Z",
      "byUserId": "5eed00010000000000000009",
      "byRole": "GUIDE",
      "reason": null
    },
    {
      "from": "CONFIRMED",
      "to": "COMPLETED",
      "at": "2026-12-25T10:24:38.097Z",
      "byUserId": "5eed00010000000000000009",
      "byRole": "GUIDE",
      "reason": null
    }
  ],
  "createdAt": "2026-12-25T10:24:36.297Z",
  "updatedAt": "2026-12-25T10:24:38.097Z"
}
```

## Endpoints

| Endpoint | What it does |
|---|---|
| [`GET /api/admin/reservations`](#get-apiadminreservations) | The bookings. |
| [`GET /api/admin/reservations/{id}`](#get-apiadminreservationsid) | One booking. |
| [`POST /api/admin/reservations/{id}/cancel`](#post-apiadminreservationsidcancel) | Cancels an active booking (waiting for payment or an answer, or confirmed). |
| [`POST /api/admin/reservations/{id}/refund`](#post-apiadminreservationsidrefund) | Gives money back on a `COMPLETED`, `NO_SHOW` or `CANCELLED` booking that was charged. |

### `GET /api/admin/reservations`

The bookings.

| | |
|---|---|
| Who may call it | Staff with the permission `BOOKINGS_VIEW` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Query parameters**

| Name | Type | Required | Default | Allowed values / limits | Meaning |
|---|---|---|---|---|---|
| `status` | string (one of) | no | none | see [statuses](#statuses) | One status |
| `offeringType` | string (one of) | no | none | `WORKSHOP`, `EXPERIENCE`, `GUIDE` | One kind |
| `offeringId` | string | no | none | a valid id (24 hexadecimal characters) | One product, experience or guide |
| `providerType` | string (one of) | no | none | `ARTISAN`, `GUIDE` | Given by an artisan or a guide |
| `providerId` | string | no | none | a valid id (24 hexadecimal characters) | One artisan or guide |
| `clientId` | string | no | none | a valid id (24 hexadecimal characters) | One client |
| `reference` | string | no | none | the whole number, any case | One booking by its number |
| `from` | string (UTC time) | no | none | — | Sessions starting from then, included |
| `to` | string (UTC time) | no | none | — | Sessions starting before then |
| `sort` | string | no | `newest` | `newest`, `start_asc`, `start_desc` | Newest booking first, or by start time |
| `page` | integer | no | 1 | ≥ 1 | Page number |
| `limit` | integer | no | 20 | 1 to 100 | Entries per page |

**Example request**

```http
GET /api/admin/reservations?providerType=GUIDE&status=COMPLETED&limit=1 HTTP/1.1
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
      "id": "6b2e446430a1b2a0d4b9fdf8",
      "reference": "MS-B-PJTQQX",
      "status": "COMPLETED",
      "startAt": "2026-12-24T08:24:37.998Z",
      "client": {
        "profileId": "5eed00020000000000000001",
        "userId": "5eed00010000000000000004",
        "name": "Sophie Martin",
        "email": "client1@example.com"
      },
      "provider": {
        "profileId": "5eed00040000000000000001",
        "userId": "5eed00010000000000000009",
        "name": "Hassan Idrissi",
        "email": "guide1@example.com"
      },
      "amount": 30000,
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

**Paging and sorting:** paged; see `sort`.

### `GET /api/admin/reservations/{id}`

One booking.

| | |
|---|---|
| Who may call it | Staff with the permission `BOOKINGS_VIEW` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The booking |

**Example request**

```http
GET /api/admin/reservations/6b2e446430a1b2a0d4b9fdf8 HTTP/1.1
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
    "client": {
      "profileId": "5eed00020000000000000001",
      "userId": "5eed00010000000000000004",
      "name": "Sophie Martin",
      "email": "client1@example.com"
    },
    "provider": {
      "profileId": "5eed00040000000000000001",
      "userId": "5eed00010000000000000009",
      "name": "Hassan Idrissi",
      "email": "guide1@example.com"
    },
    "…": "the other fields, as above"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such booking | Back to the list |

**Paging and sorting:** not a list.

### `POST /api/admin/reservations/{id}/cancel`

Cancels an active booking (waiting for payment or an answer, or confirmed).

| | |
|---|---|
| Who may call it | Staff with the permission `BOOKINGS_CANCEL` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | The client gets everything back; the client and the artisan or guide are told, with the reason |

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
POST /api/admin/reservations/6b2e446430a1b2a0d4b9fe07/cancel HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{ "reason": "Demande du client au support." }
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a booking](#a-booking) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446430a1b2a0d4b9fe07",
    "reference": "MS-B-E29EB8",
    "status": "CANCELLED",
    "cancelledBy": "ADMIN",
    "cancellationReason": "Demande du client au support.",
    "refundAmount": 30000,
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
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such booking | Back to the list |
| 409 | `BOOKING_INVALID_STATUS` | It is already closed: refund it instead | Reload the booking |
| 409 | `CONFLICT` | It was changed at the same moment elsewhere | Reload it, then let the person try again |
| 503 | `PAYMENT_UNAVAILABLE` | The payment service did not answer: nothing changed | "Try again in a moment" |

Example, `403 AUTH_FORBIDDEN`:

```json
{
  "success": false,
  "requestId": "12ee1d63-16dd-4a42-9ebb-3b07e42c2ba0",
  "error": {
    "code": "AUTH_FORBIDDEN",
    "message": "You need the permission BOOKINGS_CANCEL",
    "statusCode": 403,
    "details": { "permission": "BOOKINGS_CANCEL" }
  }
}
```

**Paging and sorting:** not a list.

### `POST /api/admin/reservations/{id}/refund`

Gives money back on a `COMPLETED`, `NO_SHOW` or `CANCELLED` booking that was charged.

| | |
|---|---|
| Who may call it | Staff with the permission `BOOKINGS_REFUND` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | The client is told; the artisan's or guide's earning goes down, or their next payout does |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The booking |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `amount` | integer | yes | ≥ 1; at most what is left to refund | — | Amount to give back, in centimes |
| `reason` | string | yes | not blank, ≤ 500 characters | — | Why: kept with the booking |

**Example request**

```http
POST /api/admin/reservations/6b2e446430a1b2a0d4b9fdf8/refund HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{ "amount": 10000, "reason": "La visite a commencé avec une heure de retard." }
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
    "refundAmount": 10000,
    "payment": {
      "id": "6b2e446430a1b2a0d4b9fdf9",
      "provider": "fake",
      "providerIntentId": "fake_pi_6b2e446430a1b2a0d4b9fdfa",
      "status": "PARTIALLY_REFUNDED",
      "amount": 30000,
      "amountCaptured": 30000,
      "amountRefunded": 10000,
      "captureBefore": "2027-01-01T10:24:36.334Z"
    },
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
| 404 | `NOT_FOUND` | No such booking | Back to the list |
| 409 | `BOOKING_INVALID_STATUS` | Still active, or never confirmed: cancel an active one instead | Reload the booking |
| 409 | `BOOKING_NOT_REFUNDABLE` | Never charged, or everything was given back already | Reload the booking |
| 409 | `CONFLICT` | Refunded, but the booking changed at the same moment | Reload it before doing anything else: the money was given back |
| 503 | `PAYMENT_UNAVAILABLE` | The payment service did not answer: nothing changed | "Try again in a moment" |

**Paging and sorting:** not a list.

## What the frontend must build

- **Screens:** the list with its filters, one booking with its history and payment, the two actions.
- **States:** loading, empty, error (with a retry), success; no result.
- **Translation keys** (every language of the app: landing and partner-dash fr, en, ar;
  admin-dash fr, en): one text per error code of this feature (`BOOKING_INVALID_STATUS`, `BOOKING_NOT_REFUNDABLE`, `PAYMENT_UNAVAILABLE`), and the texts of the
  screens, including one text per status. Suggested names: `BOOKING.ERROR.<CODE>` and `BOOKING.<KEY>`.
- **Rules to respect:** the most that can be given back is `payment.amountCaptured - payment.amountRefunded`; type dirhams, send centimes; ask before each action: money moves.

## What changed for existing screens

Nothing: this document describes the API as it already is.
