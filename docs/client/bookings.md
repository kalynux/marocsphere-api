# Booking and paying a session

> For: the landing site (visitors and clients). Added 2026-12-25 (P1.0), last changed 2026-12-28 (P2.6).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

A client books a workshop, an experience or a guide's private tour. They pick a free time, book it, and
pay: the card is **held, not charged**. The artisan or guide then accepts, and the card is charged, or
refuses, and the hold is released. A confirmed booking can be cancelled with a full refund until
48 hours before the start, and without a refund after.

**Screens that need it:** date choice on the product, experience and guide pages; payment page; "my bookings"; one booking.

## The flow

1. The page of what is booked → [`GET /api/public/offerings/{type}/{id}/slots`](#get-apipublicofferingstypeidslots) → the free times (visitors see them too; booking needs a sign-in).
2. The client chooses a time and the number of people → [`POST /api/client/reservations`](#post-apiclientreservations) → `201`: the time is held for 30 minutes.
3. They pay ([paying](#paying)) → the booking becomes `AWAITING_CONFIRMATION`: "the artisan has until … to answer" (`confirmBy`).
4. The card is declined, or nobody pays in 30 minutes → the booking is `EXPIRED`: they book again.
5. They follow it in "my bookings" → [`GET /api/client/reservations`](#get-apiclientreservations), [`GET /api/client/reservations/{id}`](#get-apiclientreservationsid). A page left before paying can pay later with the `payment` of the booking.
6. 24 hours before the start, the client is reminded, in the bell and by email: the time, the place and the phone number to call, when they are given. Not when the booking was confirmed later than that.
7. They cancel → [`POST /api/client/reservations/{id}/cancel`](#post-apiclientreservationsidcancel), after the page said what they get back (`freeCancelBy`).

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

## Paying

The answer that asks for a payment carries a `provider` and a `clientSecret`. The page does what the
provider needs:

- **`stripe`**: show Stripe's Payment Element with that `clientSecret` and confirm it with Stripe.js
  (`stripe.confirmPayment(…)`), with the site's own publishable key (`pk_…`): the API never sends it.
  Stripe tells the server a few seconds later, so reload the item every 2 seconds or so (up to about
  30 seconds) until its `status` changes.
- **`fake`** (development and the public preview, where nothing is charged): show a pretend card form and
  call [`POST /api/public/fake-payments/confirm`](#post-apipublicfake-paymentsconfirm). The item has already changed when it answers.

## What the client gets back

| The booking is | They get |
|---|---|
| `PENDING_PAYMENT` or `AWAITING_CONFIRMATION` | nothing was charged; the hold is released (`refundAmount` is `null`) |
| `CONFIRMED`, before `freeCancelBy` | everything (`refundAmount` = `amount`) |
| `CONFIRMED`, after `freeCancelBy` | nothing (`refundAmount` is `0`) |

When the artisan, the guide or MarocSphere cancels, the client always gets everything back.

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
| `durationMinutes` | integer | yes | Length of one session; `null` for a private tour |
| `amount` | integer | no | Total, in centimes |
| `currency` | string | no | Always `MAD` |
| `city` | string | yes | City |
| `meetingPoint` | string | yes | Where an experience's group meets |
| `meetingAddress` | object | yes | A workshop's full address, once the booking is `CONFIRMED`; until then show the `city` |
| `meetingAddress.id` | string | yes | The address's id; `null` on a pick-up or meeting address |
| `meetingAddress.fullName` | string | yes | Who receives the parcel, or whom to ask for |
| `meetingAddress.phone` | string | yes | Their phone number |
| `meetingAddress.line1` | string | yes | Street and number |
| `meetingAddress.line2` | string | yes | Second line |
| `meetingAddress.city` | string | no | City |
| `meetingAddress.postalCode` | string | yes | Postal code |
| `meetingAddress.countryCode` | string | no | Country, ISO 3166 code (`MA`, `FR`) |
| `meetingAddress.isDefault` | boolean | yes | Whether it is the default; `null` on a pick-up or meeting address |
| `provider` | object | no | Who gives the session |
| `provider.type` | string | no | `ARTISAN` or `GUIDE` |
| `provider.id` | string | no | Their profile id: for their page, a review or a conversation |
| `provider.name` | string | yes | Name; `null` once their account is closed |
| `provider.phone` | string | yes | Phone number, once the booking is `CONFIRMED` (then also `COMPLETED` or `NO_SHOW`); `null` before, and when they gave none |
| `message` | string | yes | The client's message |
| `paymentDueBy` | string (UTC time) | yes | Pay before; the seats are held until then |
| `confirmBy` | string (UTC time) | yes | The artisan or guide must answer before; `null` until it is paid |
| `rejectionReason` | string | yes | Why it was refused |
| `cancellationReason` | string | yes | Why it was cancelled |
| `cancelledBy` | string | yes | `CLIENT`, `ARTISAN`, `GUIDE` or `ADMIN` |
| `refundAmount` | integer | yes | Given back, in centimes: `0` for a late cancellation without a refund, `null` when nothing was charged or refunded |
| `freeCancelBy` | string (UTC time) | yes | Cancelling a confirmed booking is refunded until then (48 hours before the start). `null` once the booking is over |
| `payment` | object | yes | How to pay; only while the booking waits for its payment |
| `payment.id` | string | no | The payment's id |
| `payment.provider` | string | no | `stripe` or `fake` ([paying](#paying)) |
| `payment.status` | string | no | Status of the payment. One of `REQUIRES_PAYMENT`, `AUTHORIZED`, `CAPTURED`, `CANCELLED`, `FAILED`, `PARTIALLY_REFUNDED`, `REFUNDED` |
| `payment.clientSecret` | string | yes | What the payment form needs; `null` once it is paid |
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
  "durationMinutes": 120,
  "amount": 90000,
  "currency": "MAD",
  "city": "Safi",
  "meetingPoint": null,
  "meetingAddress": {
    "id": null,
    "fullName": "Atelier",
    "phone": "+212 600 000 000",
    "line1": "Médina",
    "line2": null,
    "city": "Safi",
    "postalCode": null,
    "countryCode": "MA",
    "isDefault": null
  },
  "provider": { "type": "ARTISAN", "id": "5eed00030000000000000001", "name": "Fatima Zahra", "phone": "+212 600 000 001" },
  "message": "Nous débutons toutes les deux.",
  "paymentDueBy": "2026-12-25T10:54:35.416Z",
  "confirmBy": "2026-12-27T10:24:35.527Z",
  "rejectionReason": null,
  "cancellationReason": null,
  "cancelledBy": null,
  "refundAmount": null,
  "freeCancelBy": "2026-12-27T08:00:00Z",
  "payment": {
    "id": "6b2e446330a1b2a0d4b9fde7",
    "provider": "fake",
    "status": "CAPTURED",
    "clientSecret": null
  },
  "createdAt": "2026-12-25T10:24:35.431Z",
  "updatedAt": "2026-12-25T10:24:35.681Z"
}
```

## Endpoints

| Endpoint | What it does |
|---|---|
| [`GET /api/public/offerings/{type}/{id}/slots`](#get-apipublicofferingstypeidslots) | When a workshop, an experience or a private tour can be booked. |
| [`POST /api/client/reservations`](#post-apiclientreservations) | Books a time and starts its payment. |
| [`POST /api/public/fake-payments/confirm`](#post-apipublicfake-paymentsconfirm) | Plays the outcome of a payment, where the server runs with the `fake` provider. |
| [`GET /api/client/reservations`](#get-apiclientreservations) | My bookings. |
| [`GET /api/client/reservations/{id}`](#get-apiclientreservationsid) | One of my bookings. |
| [`POST /api/client/reservations/{id}/cancel`](#post-apiclientreservationsidcancel) | Cancels my booking, any time before it starts. |

### `GET /api/public/offerings/{type}/{id}/slots`

When a workshop, an experience or a private tour can be booked.

| | |
|---|---|
| Who may call it | Anyone, signed in or not |
| Authentication | None |
| Rate limit | 300 calls a minute per internet address, all the public lists, searches and slots together ([basics.md](basics.md#limits)) |
| Side effects | None |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `type` | string | `workshop`, `experience` or `guide` (any case) |
| `id` | string (24 hex characters) | The product, experience or guide |

**Query parameters**

| Name | Type | Required | Default | Allowed values / limits | Meaning |
|---|---|---|---|---|---|
| `from` | string (`yyyy-MM-dd`) | no | today | — | First day, Morocco time |
| `to` | string (`yyyy-MM-dd`) | no | 13 days after `from` | not before `from`; at most 31 days in all | Last day, included |

**Example request**

```http
GET /api/public/offerings/workshop/5eed00090000000000000001/slots?from=2026-12-29&to=2026-12-31 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data.offeringType` | string | no | What is booked. One of `WORKSHOP`, `EXPERIENCE`, `GUIDE` |
| `data.offeringId` | string | no | Its id: send both back to book |
| `data.title` | string | no | Name to show |
| `data.timezone` | string | no | Always `Africa/Casablanca`: show the times in it |
| `data.unit` | string | no | `PERSON` (priced per person) or `HOUR` (per hour, private tours) |
| `data.unitPrice` | integer | no | Price of one unit, in centimes |
| `data.currency` | string | no | Always `MAD` |
| `data.durationMinutes` | integer | yes | Length of one session; `null` for a private tour |
| `data.capacity` | integer | no | Seats per session; `1` for a private tour |
| `data.minHours` | integer | yes | Shortest private tour; `null` otherwise |
| `data.maxHours` | integer | yes | Longest private tour; `null` otherwise |
| `data.minNoticeHours` | integer | no | How long before the start a booking must be made, in hours |
| `data.from` | string (`yyyy-MM-dd`) | no | First day of the answer |
| `data.to` | string (`yyyy-MM-dd`) | no | Last day of the answer, included |
| `data.slots[]` | array of objects | no | Workshops and experiences: the sessions. Empty for a private tour |
| `data.slots[].startAt` | string (UTC time) | no | Start: the `startAt` to book |
| `data.slots[].endAt` | string (UTC time) | no | End |
| `data.slots[].capacity` | integer | no | Seats of the session |
| `data.slots[].seatsLeft` | integer | no | Seats left; `0` when full or when the provider is busy then |
| `data.ranges[]` | array of objects | no | Private tours: the free stretches a tour fits in. Empty otherwise |
| `data.ranges[].startAt` | string (UTC time) | no | From |
| `data.ranges[].endAt` | string (UTC time) | no | To: the tour must end by then |

```json
{
  "success": true,
  "data": {
    "offeringType": "WORKSHOP",
    "offeringId": "5eed00090000000000000001",
    "title": "Tajine émaillé de Safi",
    "timezone": "Africa/Casablanca",
    "unit": "PERSON",
    "unitPrice": 45000,
    "currency": "MAD",
    "durationMinutes": 120,
    "capacity": 6,
    "minHours": null,
    "maxHours": null,
    "minNoticeHours": 24,
    "from": "2026-12-29",
    "to": "2026-12-31",
    "slots": [
      {
        "startAt": "2026-12-29T08:00:00Z",
        "endAt": "2026-12-29T10:00:00Z",
        "capacity": 6,
        "seatsLeft": 6
      },
      {
        "startAt": "2026-12-29T10:00:00Z",
        "endAt": "2026-12-29T12:00:00Z",
        "capacity": 6,
        "seatsLeft": 6
      },
      {
        "startAt": "2026-12-29T14:00:00Z",
        "endAt": "2026-12-29T16:00:00Z",
        "capacity": 6,
        "seatsLeft": 6
      }
    ],
    "ranges": []
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `REQUEST_MALFORMED` | A query parameter has the wrong type or an unknown value | A generic error: it is a bug in the app |
| 400 | `VALIDATION_ERROR` | `to` is before `from`, or more than 31 days are asked | A bug in the app: ask month by month |
| 404 | `NOT_FOUND` | Unknown type, or not on the marketplace | "This is no longer available" |
| 409 | `BOOKING_NOT_BOOKABLE` | On the marketplace, but its workshop or private tour is switched off | "Not bookable at the moment" |
| 429 | `RATE_LIMITED` | Too many lists and searches from this internet address | Say how long to wait, from `details.retryAfterSeconds` ([basics.md](basics.md#limits)) |

Example, `400 VALIDATION_ERROR`:

```json
{
  "success": false,
  "requestId": "9ea8abb0-5a2a-4b73-99d4-0ff4dab8d531",
  "error": {
    "code": "VALIDATION_ERROR",
    "message": "Validation failed",
    "statusCode": 400,
    "details": { "fields": { "to": "to must not be before from" } }
  }
}
```

**Paging and sorting:** not a list. Times go from `minNoticeHours` ahead (3 hours at least) to 90 days ahead. The example is cut to 3 sessions. A private tour gives `ranges` instead of `slots`: it starts on a full or half hour, lasts `minHours` to `maxHours`, and ends inside the range.

### `POST /api/client/reservations`

Books a time and starts its payment.

| | |
|---|---|
| Who may call it | A signed-in `CLIENT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | Holds the seats for 30 minutes; creates a payment |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `offeringType` | string | yes | `WORKSHOP`, `EXPERIENCE`, `GUIDE` | — | What is booked; `GUIDE` is a private tour |
| `offeringId` | string | yes | not blank | — | The product, experience or guide id |
| `startAt` | string (UTC time) | yes | — | — | A slot's `startAt`; for a private tour, any full or half hour inside a range |
| `participants` | integer | yes for `WORKSHOP` and `EXPERIENCE` | 1 to 50; at most the seats left | `1` for a private tour | Number of people. Workshops and experiences are priced per person; for a private tour it only informs the guide |
| `hours` | integer | yes for `GUIDE` | 1 to 12; the guide's `minHours` to `maxHours` | none | Length of the private tour |
| `message` | string | no | ≤ 1 000 characters | none | A word to the artisan or guide |

**Example request**

```http
POST /api/client/reservations HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{
  "offeringType": "WORKSHOP",
  "offeringId": "5eed00090000000000000001",
  "startAt": "2026-12-29T08:00:00Z",
  "participants": 2,
  "message": "Nous débutons toutes les deux."
}
```

**Success: `201 Created`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data.reservation` | object | no | The booking ([a booking](#a-booking)) |
| `data.payment` | object | no | How to pay for it |
| `data.payment.id` | string | no | The payment's id |
| `data.payment.provider` | string | no | `stripe` or `fake` ([paying](#paying)) |
| `data.payment.status` | string | no | Status of the payment. One of `REQUIRES_PAYMENT`, `AUTHORIZED`, `CAPTURED`, `CANCELLED`, `FAILED`, `PARTIALLY_REFUNDED`, `REFUNDED` |
| `data.payment.clientSecret` | string | yes | What the payment form needs; `null` once it is paid |

```json
{
  "success": true,
  "data": {
    "reservation": {
      "id": "6b2e446330a1b2a0d4b9fde6",
      "reference": "MS-B-89FAZS",
      "offeringType": "WORKSHOP",
      "offeringId": "5eed00090000000000000001",
      "status": "PENDING_PAYMENT",
      "startAt": "2026-12-29T08:00:00Z",
      "endAt": "2026-12-29T10:00:00Z",
      "timezone": "Africa/Casablanca",
      "participants": 2,
      "hours": null,
      "title": "Tajine émaillé de Safi",
      "unit": "PERSON",
      "unitPrice": 45000,
      "durationMinutes": 120,
      "amount": 90000,
      "currency": "MAD",
      "city": "Safi",
      "meetingPoint": null,
      "meetingAddress": null,
      "provider": { "type": "ARTISAN", "id": "5eed00030000000000000001", "name": "Fatima Zahra", "phone": null },
      "message": "Nous débutons toutes les deux.",
      "paymentDueBy": "2026-12-25T10:54:35.416Z",
      "confirmBy": null,
      "rejectionReason": null,
      "cancellationReason": null,
      "cancelledBy": null,
      "refundAmount": null,
      "freeCancelBy": "2026-12-27T08:00:00Z",
      "payment": {
        "id": "6b2e446330a1b2a0d4b9fde7",
        "provider": "fake",
        "status": "REQUIRES_PAYMENT",
        "clientSecret": "fake_pi_6b2e44…_secret_…"
      },
      "createdAt": "2026-12-25T10:24:35.431Z",
      "updatedAt": "2026-12-25T10:24:35.449Z"
    },
    "payment": {
      "id": "6b2e446330a1b2a0d4b9fde7",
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
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value has the wrong type | A generic error: it is a bug in the app |
| 400 | `VALIDATION_ERROR` | A field is wrong: more people than a session takes, `hours` missing or out of range… | Show each message under its field |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 403 | `EMAIL_NOT_VERIFIED` | The person has not confirmed their email address yet: nothing was done | "Confirm your address first", with "Send again" ([email-verification.md](email-verification.md)) |
| 404 | `NOT_FOUND` | Not on the marketplace any more | "This is no longer available" |
| 409 | `BOOKING_NOT_BOOKABLE` | Its workshop or private tour is switched off | "Not bookable at the moment" |
| 409 | `BOOKING_SLOT_UNAVAILABLE` | Not an offered time, too soon, or the artisan or guide is busy then | Reload the free times |
| 409 | `BOOKING_SLOT_FULL` | Not enough seats left: `details.seatsLeft` | "Only N places left", reload the free times |
| 409 | `CONFLICT` | Many people are booking at the same moment | "Try again" |
| 503 | `PAYMENT_UNAVAILABLE` | The payment could not start: nothing is held | "Try again in a moment" |

Example, `409 BOOKING_SLOT_FULL`:

```json
{
  "success": false,
  "requestId": "c22e12e6-8ca7-4893-bf42-fa14a270b4b7",
  "error": {
    "code": "BOOKING_SLOT_FULL",
    "message": "Only 4 places are left in this session",
    "statusCode": 409,
    "details": { "seatsLeft": 4 }
  }
}
```

**Paging and sorting:** not a list.

### `POST /api/public/fake-payments/confirm`

Plays the outcome of a payment, where the server runs with the `fake` provider. It does not exist in production (`404`).

| | |
|---|---|
| Who may call it | Anyone, signed in or not |
| Authentication | None |
| Rate limit | None |
| Side effects | `SUCCEEDED`: the booking becomes `AWAITING_CONFIRMATION`. `FAILED` or `CANCELED`: it becomes `EXPIRED`. `REQUIRES_ACTION`: nothing, it expires after 30 minutes |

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
  "data": { "paymentId": "6b2e446330a1b2a0d4b9fde7", "result": "SUCCEEDED", "status": "AUTHORIZED" }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | A field is missing or wrong: `details.fields` names each one | Show each message under its field |
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value has the wrong type | A generic error: it is a bug in the app |
| 404 | `NOT_FOUND` | Unknown `clientSecret`, or the server does not run with the `fake` provider | A generic error |
| 409 | `PAYMENT_NOT_PAYABLE` | This payment is not waiting any more (already paid, declined or expired) | Reload the item: it says what happened |

Example, `409 PAYMENT_NOT_PAYABLE`:

```json
{
  "success": false,
  "requestId": "d4c7c441-04b9-4117-afe0-82f48aa0baef",
  "error": {
    "code": "PAYMENT_NOT_PAYABLE",
    "message": "This payment is not waiting to be paid",
    "statusCode": 409
  }
}
```

**Paging and sorting:** not a list.

### `GET /api/client/reservations`

My bookings.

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
| `offeringType` | string (one of) | no | none | `WORKSHOP`, `EXPERIENCE`, `GUIDE` | One kind |
| `sort` | string | no | `newest` | `newest`, `start_asc`, `start_desc` | Newest booking first, or by start time |
| `page` | integer | no | 1 | ≥ 1 | Page number |
| `limit` | integer | no | 20 | 1 to 100 | Entries per page |

**Example request**

```http
GET /api/client/reservations?status=CONFIRMED&limit=1 HTTP/1.1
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
      "status": "CONFIRMED",
      "startAt": "2026-12-29T08:00:00Z",
      "title": "Tajine émaillé de Safi",
      "amount": 90000,
      "provider": { "type": "ARTISAN", "id": "5eed00030000000000000001", "name": "Fatima Zahra", "phone": "+212 600 000 001" },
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

### `GET /api/client/reservations/{id}`

One of my bookings.

| | |
|---|---|
| Who may call it | A signed-in `CLIENT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The booking |

**Example request**

```http
GET /api/client/reservations/6b2e446330a1b2a0d4b9fde6 HTTP/1.1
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
    "offeringType": "WORKSHOP",
    "offeringId": "5eed00090000000000000001",
    "status": "PENDING_PAYMENT",
    "startAt": "2026-12-29T08:00:00Z",
    "endAt": "2026-12-29T10:00:00Z",
    "timezone": "Africa/Casablanca",
    "participants": 2,
    "hours": null,
    "title": "Tajine émaillé de Safi",
    "unit": "PERSON",
    "unitPrice": 45000,
    "durationMinutes": 120,
    "amount": 90000,
    "currency": "MAD",
    "city": "Safi",
    "meetingPoint": null,
    "meetingAddress": null,
    "provider": { "type": "ARTISAN", "id": "5eed00030000000000000001", "name": "Fatima Zahra", "phone": null },
    "message": "Nous débutons toutes les deux.",
    "paymentDueBy": "2026-12-25T10:54:35.416Z",
    "confirmBy": null,
    "rejectionReason": null,
    "cancellationReason": null,
    "cancelledBy": null,
    "refundAmount": null,
    "freeCancelBy": "2026-12-27T08:00:00Z",
    "payment": {
      "id": "6b2e446330a1b2a0d4b9fde7",
      "provider": "fake",
      "status": "REQUIRES_PAYMENT",
      "clientSecret": "fake_pi_6b2e44…_secret_…"
    },
    "createdAt": "2026-12-25T10:24:35.431Z",
    "updatedAt": "2026-12-25T10:24:35.449Z"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such booking of mine | "Not found", back to my bookings |

**Paging and sorting:** not a list.

### `POST /api/client/reservations/{id}/cancel`

Cancels my booking, any time before it starts.

| | |
|---|---|
| Who may call it | A signed-in `CLIENT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | Releases or refunds the card (see [what the client gets back](#what-the-client-gets-back)); tells the artisan or guide when they had seen it |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The booking |

**Body** (`application/json`, optional)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `reason` | string | no | ≤ 500 characters | none | Why |

**Example request**

```http
POST /api/client/reservations/6b2e446430a1b2a0d4b9fe02/cancel HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{ "reason": "Changement de programme." }
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a booking](#a-booking) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446430a1b2a0d4b9fe02",
    "reference": "MS-B-6ZZNNT",
    "status": "CANCELLED",
    "cancelledBy": "CLIENT",
    "cancellationReason": "Changement de programme.",
    "amount": 30000,
    "refundAmount": 30000,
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
| 404 | `NOT_FOUND` | No such booking of mine | "Not found", back to my bookings |
| 409 | `BOOKING_INVALID_STATUS` | It already started, or is already over | Reload the booking |
| 409 | `CONFLICT` | It was changed at the same moment elsewhere | Reload it, then let the person try again |
| 503 | `PAYMENT_UNAVAILABLE` | The payment service did not answer: nothing changed | "Try again in a moment" |

**Paging and sorting:** not a list.

## What the frontend must build

- **Screens:** the date and people choice, the payment page (both providers), the list, one booking with its actions.
- **States:** loading, empty, error (with a retry), success; no free time in the period, payment being checked, time held with a countdown to `paymentDueBy`, booking expired.
- **Translation keys** (every language of the app: landing and partner-dash fr, en, ar;
  admin-dash fr, en): one text per error code of this feature (`BOOKING_INVALID_STATUS`, `BOOKING_NOT_BOOKABLE`, `BOOKING_SLOT_FULL`, `BOOKING_SLOT_UNAVAILABLE`, `PAYMENT_NOT_PAYABLE`, `PAYMENT_UNAVAILABLE`), and the texts of the
  screens, including one text per status. Suggested names: `BOOKING.ERROR.<CODE>` and `BOOKING.<KEY>`.
- **Rules to respect:** show times in `timezone`, never with a fixed offset (`Intl.DateTimeFormat` with `timeZone: 'Africa/Casablanca'`); say before paying that the card is held, and charged when accepted; say before cancelling what is refunded; show the address of a workshop and `provider.phone` only when they are given.

## What changed for existing screens

- **2026-12-28 (P2.6):** `provider` has one more field, `phone`: show it on a confirmed booking, as a link that calls
  (`tel:`).
