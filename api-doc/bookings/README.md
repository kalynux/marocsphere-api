# Bookings — availability, slots, reservations, payment

Step 3.5; Stripe and refunds 3.12. Source: `modules/bookings/`, `modules/payments/`. Shared rules (envelope, paging, roles):
[../README.md](../README.md).

Three things can be booked (ADR-002 D-1), called **offerings**:

| `offeringType` | What | `offeringId` | Priced | Provider |
|---|---|---|---|---|
| `WORKSHOP` | a product's workshop ([catalog](../catalog/README.md)) | the product id | per person, fixed sessions | the artisan |
| `EXPERIENCE` | an [experience](../experiences/README.md) | the experience id | per person, fixed sessions | the guide |
| `GUIDE` | a guide's private tour ([guides](../guides/README.md)) | the **guide** id | per hour | the guide |

How it goes:

1. The provider sets **when** each offering can be booked: a week of opening windows.
2. The client picks a time from the public **slots** and books it. The time is held for
   30 minutes while they pay (`PENDING_PAYMENT`).
3. The client pays. The card is **held, not charged** (`AWAITING_CONFIRMATION`).
4. The provider **accepts** (the card is charged, `CONFIRMED`) or **rejects** (the hold is
   released, `REJECTED`). Without an answer by `confirmBy`, the booking expires and the hold is
   released.
5. After the session the provider marks it `COMPLETED` or `NO_SHOW`; otherwise it is completed
   automatically 48 h after its end.
   The client is then invited to [review](../reviews/README.md) the artisan or guide.

Each step also writes a [notification](../notifications/README.md) for whoever must know.

**One session at a time.** An artisan or a guide is busy during every active booking, whatever
it is for: a guide booked for an experience at 09:00–12:00 cannot be booked for a private tour at
10:00, and the other experience's 09:00 session shows no seats (D-54). Only clients sharing one
session of one offering sit side by side, up to its capacity. Two clients booking the last seat
at the same moment never both get it.

Prices and amounts are integers in **centimes** of MAD (`20000` is 200.00 MAD), as everywhere.
Times are UTC instants (`2027-01-15T09:00:00Z`); show them in the `timezone` given with them,
always `Africa/Casablanca`. Convert with the time zone, never with a fixed offset (in JavaScript,
`Intl.DateTimeFormat(…, { timeZone: 'Africa/Casablanca' })`): Morocco's offset changes, during
Ramadan and when the law changes (UTC+1 until September 2026, UTC+0 since, in the time zone data
of the end of 2026). The server follows its Java runtime's time zone data, refreshed with each
image build.

| Endpoint | Who | What |
|---|---|---|
| `GET /api/artisan/products/{id}/availability` | ARTISAN | A workshop's week |
| `PUT /api/artisan/products/{id}/availability` | ARTISAN | Replace it |
| `GET /api/guide/experiences/{id}/availability` | GUIDE | An experience's week |
| `PUT /api/guide/experiences/{id}/availability` | GUIDE | Replace it |
| `GET /api/guide/private-tour/availability` | GUIDE | My private tour's week |
| `PUT /api/guide/private-tour/availability` | GUIDE | Replace it |
| `GET /api/public/offerings/{type}/{id}/slots?from=&to=` | anyone | What can be booked |
| `POST /api/client/reservations` | CLIENT | Book (`201`) |
| `GET /api/client/reservations?status=&offeringType=&sort=&page=&limit=` | CLIENT | My bookings |
| `GET /api/client/reservations/{id}` | CLIENT | One of my bookings |
| `POST /api/client/reservations/{id}/cancel` | CLIENT | Cancel it |
| `POST /api/public/fake-payments/confirm` | anyone | Pay, with the fake provider only (see below) |
| `GET /api/artisan/reservations?status=&offeringType=&offeringId=&sort=&page=&limit=` | ARTISAN | Bookings of my workshops |
| `GET /api/guide/reservations?…` (same) | GUIDE | Bookings of my experiences and private tour |
| `GET /api/{artisan,guide}/reservations/{id}` | ARTISAN, GUIDE | One of them |
| `POST /api/{artisan,guide}/reservations/{id}/accept` | ARTISAN, GUIDE | Accept: the client is charged |
| `POST /api/{artisan,guide}/reservations/{id}/reject` | ARTISAN, GUIDE | Reject, with a reason |
| `POST /api/{artisan,guide}/reservations/{id}/cancel` | ARTISAN, GUIDE | Cancel a confirmed booking, with a reason |
| `POST /api/{artisan,guide}/reservations/{id}/complete` | ARTISAN, GUIDE | The session took place |
| `POST /api/{artisan,guide}/reservations/{id}/no-show` | ARTISAN, GUIDE | The client did not come |
| `GET /api/admin/reservations?…` | `BOOKINGS_VIEW` | Every booking |
| `GET /api/admin/reservations/{id}` | `BOOKINGS_VIEW` | One booking, with its history and payment |
| `POST /api/admin/reservations/{id}/cancel` | `BOOKINGS_CANCEL` | Cancel any active booking, with a reason |
| `POST /api/admin/reservations/{id}/refund` | `BOOKINGS_REFUND` | Give money back on a closed booking (3.12) |

---

## Availability (the provider)

A **week** of opening windows per offering, plus whole days off. `GET` answers an empty week when
none is set yet; `PUT` replaces the whole thing.

```json
{
  "weekly": [
    { "dayOfWeek": 1, "start": "09:00", "end": "13:00" },
    { "dayOfWeek": 1, "start": "15:00", "end": "17:00" },
    { "dayOfWeek": 6, "start": "09:00", "end": "12:00" }
  ],
  "blockedDates": ["2027-01-14", "2027-03-31"]
}
```

| Field | Rules |
|---|---|
| `weekly` | required, ≤ 35 windows. An **empty list closes bookings**; bookings already made stay |
| `dayOfWeek` | `0` Sunday … `6` Saturday (JavaScript's `getDay()`) |
| `start`, `end` | `HH:mm` on a quarter hour (`09:00`, `17:45`), Morocco time; `end` after `start`, the same day |
| `blockedDates` | ≤ 366 local dates (`yyyy-MM-dd`) with no session. Past dates are dropped |

A window must also fit **one session**: the workshop's or experience's duration, or the private
tour's minimum hours. Two windows of the same day must not overlap. Mistakes come back together:

```json
"details": { "fields": {
  "weekly[1]": "Overlaps another window of the same day",
  "weekly[3].end": "The window is shorter than one session (120 min)"
} }
```

The answer (both `GET` and `PUT`):

```json
{
  "offeringType": "WORKSHOP", "offeringId": "…", "timezone": "Africa/Casablanca",
  "weekly": [ { "dayOfWeek": 1, "start": "09:00", "end": "13:00" } ],
  "blockedDates": ["2027-01-14"],
  "updatedAt": "2026-12-22T10:00:00Z"
}
```

`weekly` comes back sorted by day, then start. Availability can be set on a draft too: nothing
can be booked until the offering is on the marketplace.

| Status | When |
|---|---|
| `400 VALIDATION_ERROR` | See above |
| `404 NOT_FOUND` | Not my product or experience |
| `409 CONFLICT` | Saved meanwhile from another tab: reload |

---

## Slots (anyone)

`GET /api/public/offerings/{type}/{id}/slots?from=2027-01-15&to=2027-01-21`

- `{type}`: `workshop`, `experience` or `guide` (any case). For `guide`, `{id}` is the guide id.
- `from`, `to`: local dates, both included. Default: today and the next 13 days. At most 31 days
  at once.

A workshop or an experience answers **`slots`**:

```json
{
  "offeringType": "WORKSHOP", "offeringId": "…", "title": "Tajine en terre de Safi",
  "timezone": "Africa/Casablanca", "unit": "PERSON", "unitPrice": 45000, "currency": "MAD",
  "durationMinutes": 120, "capacity": 6, "minHours": null, "maxHours": null,
  "minNoticeHours": 24, "from": "2027-01-15", "to": "2027-01-21",
  "slots": [
    { "startAt": "2027-01-15T09:00:00Z", "endAt": "2027-01-15T11:00:00Z", "capacity": 6, "seatsLeft": 4 },
    { "startAt": "2027-01-15T11:00:00Z", "endAt": "2027-01-15T13:00:00Z", "capacity": 6, "seatsLeft": 0 }
  ],
  "ranges": []
}
```

Each window is cut into back-to-back sessions from its start (09:00–13:00 with 2 h gives 09:00
and 11:00). `seatsLeft: 0` means full, or the provider is busy then with another booking: show it
as unavailable.

A private tour answers **`ranges`**: the free stretches the client books hours inside.

```json
{
  "offeringType": "GUIDE", "offeringId": "…", "title": "Private tour with Youssef",
  "unit": "HOUR", "unitPrice": 15000, "durationMinutes": null, "capacity": 1,
  "minHours": 2, "maxHours": 8, "minNoticeHours": 24,
  "slots": [],
  "ranges": [
    { "startAt": "2027-01-15T08:00:00Z", "endAt": "2027-01-15T10:00:00Z" },
    { "startAt": "2027-01-15T12:00:00Z", "endAt": "2027-01-15T18:00:00Z" }
  ]
}
```

A tour starts on the hour or the half hour, lasts `minHours` to `maxHours` and must end by the
range's `endAt`. Ranges shorter than `minHours` are left out.

Sessions are offered from `minNoticeHours` ahead (the offering's notice, at least 3 h) up to 90
days ahead.

| Status | When |
|---|---|
| `400 VALIDATION_ERROR` | `to` before `from`, or more than 31 days (`details.fields.to`) |
| `404 NOT_FOUND` | Unknown type, or not on the marketplace |
| `409 BOOKING_NOT_BOOKABLE` | On the marketplace, but its workshop or private tour is switched off |

---

## Booking (the client)

`POST /api/client/reservations`

```json
{
  "offeringType": "WORKSHOP",
  "offeringId": "…",
  "startAt": "2027-01-15T09:00:00Z",
  "participants": 2,
  "message": "We are two beginners"
}
```

| Field | Rules |
|---|---|
| `offeringType`, `offeringId` | required |
| `startAt` | required: a slot's `startAt`, or for a private tour any :00 / :30 inside a range |
| `participants` | workshops and experiences: required, 1 to `capacity` (the price is per person). Private tour: optional (default 1), only tells the guide the group's size |
| `hours` | private tour only: required, `minHours` to `maxHours` |
| `message` | optional, ≤ 1000: shown to the provider |

`amount` = `unitPrice` × participants, or × hours for a private tour. The answer (`201`) is the
booking and how to pay for it:

```json
{
  "reservation": {
    "id": "…", "reference": "MS-B-7KQ2XM",
    "offeringType": "WORKSHOP", "offeringId": "…", "status": "PENDING_PAYMENT",
    "startAt": "2027-01-15T09:00:00Z", "endAt": "2027-01-15T11:00:00Z", "timezone": "Africa/Casablanca",
    "participants": 2, "hours": null,
    "title": "Tajine en terre de Safi", "unit": "PERSON", "unitPrice": 45000, "durationMinutes": 120,
    "amount": 90000, "currency": "MAD",
    "city": "Safi", "meetingPoint": null, "meetingAddress": null,
    "provider": { "type": "ARTISAN", "id": "…", "name": "Fatima Benali" },
    "message": "We are two beginners",
    "paymentDueBy": "2026-12-22T10:30:00Z", "confirmBy": null,
    "rejectionReason": null, "cancellationReason": null, "cancelledBy": null, "refundAmount": null,
    "freeCancelBy": "2027-01-13T09:00:00Z",
    "payment": { "id": "…", "provider": "fake", "status": "REQUIRES_PAYMENT", "clientSecret": "fake_pi_…_secret_…" },
    "createdAt": "…", "updatedAt": "…"
  },
  "payment": { "id": "…", "provider": "fake", "status": "REQUIRES_PAYMENT", "clientSecret": "fake_pi_…_secret_…" }
}
```

- `reference` is what the client and the provider read out on the phone.
- `title`, `unitPrice`, the place… are a **snapshot**: a later change of the offering never
  changes a booking.
- `meetingAddress` (a workshop's full address) appears once the booking is `CONFIRMED`; until
  then only the `city`. An experience's `meetingPoint` is public anyway.
- `payment.clientSecret` is there while the booking waits for payment, also in the booking's
  `GET`, so a client who left the page can pay later (before `paymentDueBy`).

| Status | When |
|---|---|
| `400 VALIDATION_ERROR` | `participants` above the capacity, `hours` missing or out of range |
| `404 NOT_FOUND` | Not on the marketplace (or no client profile) |
| `409 BOOKING_NOT_BOOKABLE` | Its workshop or private tour is switched off |
| `409 BOOKING_SLOT_UNAVAILABLE` | Not an offered slot, too soon, too far, a blocked day, or the provider is busy then |
| `409 BOOKING_SLOT_FULL` | Not enough seats left: `details.seatsLeft` |
| `409 CONFLICT` | Many clients booking this provider at the same moment: try again |
| `503 PAYMENT_UNAVAILABLE` | The payment could not start: nothing is held, try again |

---

## Paying

The booking answer carries `payment.provider` and `payment.clientSecret`. What the page does
depends on the provider the server runs with (3.12, D-67):

### `"provider": "stripe"`

The page shows **Stripe's Payment Element** with that `clientSecret` and confirms it with
Stripe.js (`stripe.confirmPayment(...)`), using the frontend's own publishable key
(`pk_live_…` / `pk_test_…`, set in the frontend's config: the API never sends it). The card
is only **held**: it is charged when the provider accepts.

Stripe then tells the API by webhook, usually within seconds. After `confirmPayment` succeeds,
**reload the booking every 2 s or so** (up to about 30 s) until `status` leaves
`PENDING_PAYMENT`. Payment pages, webhooks and refunds: [payments/README.md](../payments/README.md).

### `"provider": "fake"`

For development and demos, a **fake provider** takes no money (D-49). It exists only with
`PAYMENT_PROVIDER=fake`, and production refuses to start with it. The page shows a pretend card
form and sends:

`POST /api/public/fake-payments/confirm`

```json
{ "clientSecret": "fake_pi_…_secret_…", "result": "SUCCEEDED" }
```

`result` is optional (the server's `FAKE_PAYMENT_RESULT` decides, normally `SUCCEEDED`). For demos:

| `result` | What happens |
|---|---|
| `SUCCEEDED` | The card is held: the booking becomes `AWAITING_CONFIRMATION` |
| `FAILED` | The card is declined: the booking becomes `EXPIRED`, its seats free again |
| `CANCELED` | The client gave up: the same |
| `REQUIRES_ACTION` | Nothing happens (3-D Secure never completed): the booking expires after 30 minutes |

Answer: `{ "paymentId": "…", "result": "SUCCEEDED", "status": "AUTHORIZED" }`, and the booking
has already moved. A second confirm answers `409 PAYMENT_NOT_PAYABLE`; an unknown secret `404`.
The fake hands the server the same event Stripe's webhook would, so both run one code path.

A declined card ends the booking: the client books again. A payment that arrives after
`paymentDueBy` is released at once and the booking ends `EXPIRED` (the time may already be
someone else's).

After paying, reload the booking: `status` is `AWAITING_CONFIRMATION` and `confirmBy` says by
when the provider must answer (48 h at most, and at least 2 h before the start).

---

## Statuses

| `status` | Means | Holds the time |
|---|---|---|
| `PENDING_PAYMENT` | Booked, waiting for payment until `paymentDueBy` | yes, until `paymentDueBy` |
| `AWAITING_CONFIRMATION` | Paid (card held), waiting for the provider until `confirmBy` | yes |
| `CONFIRMED` | Accepted: the card was charged | yes |
| `COMPLETED` | The session took place | — |
| `NO_SHOW` | The client did not come (not refunded) | — |
| `REJECTED` | The provider said no: `rejectionReason`; nothing charged | — |
| `EXPIRED` | Not paid in time, declined, or not answered in time; nothing charged | — |
| `CANCELLED` | Cancelled by `cancelledBy` (`CLIENT`, `ARTISAN`, `GUIDE`, `ADMIN`): `cancellationReason`, `refundAmount` | — |

Any action on a booking in the wrong status answers `409 BOOKING_INVALID_STATUS`, and one that
changed meanwhile `409 CONFLICT` (reload). An action whose payment call fails answers
`503 PAYMENT_UNAVAILABLE` and changes nothing.

---

## Cancelling (the client)

`POST /api/client/reservations/{id}/cancel` with an optional `{ "reason": "≤ 500" }`, any time
**before the start** (D-44):

| The booking is | The client gets |
|---|---|
| `PENDING_PAYMENT` or `AWAITING_CONFIRMATION` | nothing was charged: the hold is released, `refundAmount: null` |
| `CONFIRMED`, 48 h or more before the start | a full refund: `refundAmount` = `amount` |
| `CONFIRMED`, less than 48 h before | no refund: `refundAmount: 0` |

The client's booking carries `freeCancelBy` while it is active (`PENDING_PAYMENT`,
`AWAITING_CONFIRMATION`, `CONFIRMED`): `BOOKING_FREE_CANCEL_HOURS` (48 by default) before the start.
Pages say from it whether cancelling a confirmed booking is refunded; it is `null` otherwise.

After the start: `409 BOOKING_INVALID_STATUS`. Show the rule before the client confirms (48 h is
`BOOKING_FREE_CANCEL_HOURS` on the server).

---

## Answering bookings (the artisan or guide)

The lists hold only the bookings of my own offerings; another provider's booking answers `404`.

```json
{
  "id": "…", "reference": "MS-B-7KQ2XM", "offeringType": "WORKSHOP", "offeringId": "…",
  "status": "AWAITING_CONFIRMATION",
  "startAt": "…", "endAt": "…", "timezone": "Africa/Casablanca",
  "participants": 2, "hours": null, "title": "Tajine en terre de Safi",
  "unit": "PERSON", "unitPrice": 45000, "amount": 90000, "currency": "MAD", "commissionPercent": 5,
  "client": { "id": "…", "firstName": "Amina", "lastName": "Tazi", "phone": null },
  "message": "We are two beginners", "confirmBy": "2026-12-24T10:00:00Z",
  "rejectionReason": null, "cancellationReason": null, "cancelledBy": null, "refundAmount": null,
  "createdAt": "…", "updatedAt": "…"
}
```

- The client's `phone` appears once the booking is `CONFIRMED`. `client.id` is their profile id:
  send it to `POST /api/{artisan,guide}/conversations` to write to them ([messaging](../messaging/README.md)).
- `commissionPercent` is the platform's share recorded when the client booked (what the
  provider is paid arrives with Step 3.12).
- **Accept** (`AWAITING_CONFIRMATION`, before `confirmBy`): the client is charged → `CONFIRMED`.
- **Reject** (`AWAITING_CONFIRMATION`): `{ "reason": "…" }` is **required**, the client reads it.
- **Cancel** (`CONFIRMED`, before the end): `{ "reason": "…" }` required; the client is refunded
  in full.
- **Complete** / **No-show** (`CONFIRMED`, after the end). A no-show is not refunded.
- `sort`: `newest` (default), `start_asc` (the agenda), `start_desc`.

| Status | When |
|---|---|
| `400 VALIDATION_ERROR` | A required `reason` is missing (`details.fields.reason`) |
| `409 BOOKING_INVALID_STATUS` | Wrong status, `confirmBy` passed, or the session has not ended yet |

---

## Admin

`GET /api/admin/reservations` filters on `status`, `offeringType`, `offeringId`, `providerType`
(`ARTISAN`, `GUIDE`), `providerId`, `clientId` (profile ids), `reference` (any case), `from` /
`to` (instants, on the start; `from` included). Each entry has everything above, plus:

```json
{
  "snapshot": { "title": "…", "unitPrice": 45000, "unit": "PERSON", "durationMinutes": 120,
                "meetingPoint": null, "meetingAddress": { "…": "…" }, "city": "Safi" },
  "client":   { "profileId": "…", "userId": "…", "name": "Amina Tazi", "email": "amina@example.com" },
  "providerType": "ARTISAN",
  "provider": { "profileId": "…", "userId": "…", "name": "Fatima Benali", "email": "…" },
  "captureBefore": "…",
  "payment": { "id": "…", "provider": "fake", "providerIntentId": "fake_pi_…", "status": "CAPTURED",
               "amount": 90000, "amountCaptured": 90000, "amountRefunded": 0, "captureBefore": "…" },
  "statusHistory": [
    { "from": null, "to": "PENDING_PAYMENT", "at": "…", "byUserId": "…", "byRole": "CLIENT", "reason": null },
    { "from": "PENDING_PAYMENT", "to": "AWAITING_CONFIRMATION", "at": "…", "byUserId": null, "byRole": "SYSTEM", "reason": null }
  ]
}
```

`POST /api/admin/reservations/{id}/cancel` (`BOOKINGS_CANCEL`) cancels any active booking with
a **required** `reason` and always refunds in full. It replaces the legacy `DELETE`: bookings are
never deleted.

### Refunding a closed booking (3.12)

`POST /api/admin/reservations/{id}/refund` (`BOOKINGS_REFUND`) gives money back on a `COMPLETED`,
`NO_SHOW` or `CANCELLED` booking that was charged (a goodwill gesture, a complaint settled):

```json
{ "amount": 10000, "reason": "The session started an hour late" }
```

- `amount` in centimes, at least 1 and at most what is left (`payment.amountCaptured -
  payment.amountRefunded`); `reason` required, ≤ 500 characters.
- The answer is the booking: `refundAmount` adds up every refund made on it.
- The client is told (`CLIENT_BOOKING_REFUNDED`). The provider's earning goes down; if it was
  already paid out, the next payout deducts it ([payouts/README.md](../payouts/README.md)).
- To refund an active booking, cancel it instead.

| Status | When |
|---|---|
| `400 VALIDATION_ERROR` | `amount` missing, below 1 or above what is left (`details.fields.amount`); `reason` missing |
| `409 BOOKING_INVALID_STATUS` | The booking is still active (or rejected, expired) |
| `409 BOOKING_NOT_REFUNDABLE` | It was never charged, or everything was already refunded |
| `503 PAYMENT_UNAVAILABLE` | The payment provider did not answer: nothing was refunded, try again |

---

## Background jobs

The server sweeps bookings on its own (only one copy of the API runs each job at a time):

| Every | Does |
|---|---|
| 5 min | `PENDING_PAYMENT` past `paymentDueBy` → `EXPIRED` |
| 5 min | `AWAITING_CONFIRMATION` past `confirmBy` → `EXPIRED`, the card released |
| 1 h | `CONFIRMED` that ended 48 h ago → `COMPLETED` |

An unpaid booking stops holding its time as soon as `paymentDueBy` passes, even before the sweep.

A charged booking that closes (completed, no-show, or cancelled with money kept) earns its
provider an **earning**, paid out later: [payouts/README.md](../payouts/README.md).
