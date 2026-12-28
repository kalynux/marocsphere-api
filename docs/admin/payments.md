# Payments

> For: admin-dash (staff). Added 2026-12-25 (P1.0), last changed 2026-12-28 (P3.3).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

Every payment made on the platform: a booking (the card is held, then charged when the booking is
accepted) or a checkout of one or more orders (charged at once). Staff only read here: money is given back
from the booking or the order.

**Screens that need it:** payment list, one payment.

## The flow

1. The list → [`GET /api/admin/payments`](#get-apiadminpayments); one opens → [`GET /api/admin/payments/{id}`](#get-apiadminpaymentsid).
2. To give money back, open what it pays: `purpose` `BOOKING` → [bookings-management.md](bookings-management.md); `ORDER` → the orders with this `checkoutId` ([orders-management.md](orders-management.md)).

## Statuses

| `status` | Meaning |
|---|---|
| `REQUIRES_PAYMENT` | Started, not paid yet |
| `AUTHORIZED` | The card is held, not charged |
| `CAPTURED` | Charged |
| `CANCELLED` | Given up, or the hold was released: nothing was charged |
| `FAILED` | Declined: nothing was charged |
| `PARTIALLY_REFUNDED` | A part was given back |
| `REFUNDED` | Everything was given back |

## A payment

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | The payment's id |
| `purpose` | string | no | What it pays: `BOOKING` or `ORDER` (a checkout, one or more orders) |
| `purposeId` | string | no | The booking's id, or the checkout's `checkoutId` |
| `clientId` | string | no | The client's profile id |
| `provider` | string | no | `stripe` or `fake` |
| `providerIntentId` | string | yes | Its number at the payment service |
| `amount` | integer | no | Amount, in centimes |
| `currency` | string | no | Always `MAD` |
| `captureMethod` | string | no | `MANUAL` (held, then charged when the booking is accepted) or `AUTOMATIC` (charged at once) |
| `status` | string | no | Where it stands ([statuses](#statuses)). One of `REQUIRES_PAYMENT`, `AUTHORIZED`, `CAPTURED`, `CANCELLED`, `FAILED`, `PARTIALLY_REFUNDED`, `REFUNDED` |
| `captureBefore` | string (UTC time) | yes | The card hold ends then |
| `amountCaptured` | integer | no | Charged so far, in centimes |
| `capturedAt` | string (UTC time) | yes | When the client was charged; `null` while nothing was. The [money figures](statistics.md#get-apiadminstatsmoney) count the charge on this day |
| `amountRefunded` | integer | no | Given back so far, in centimes |
| `refundable` | integer | no | What can still be given back, in centimes |
| `refunds[]` | array of objects | no | Every refund |
| `refunds[].id` | string | no | Its number at the payment service |
| `refunds[].amount` | integer | no | Amount, in centimes |
| `refunds[].reason` | string | yes | Why |
| `refunds[].at` | string (UTC time) | no | When |
| `failureReason` | string | yes | Why it was declined, in the payment service's words |
| `fee` | object | yes | The payment service's fee, once known |
| `fee.amount` | integer | no | Amount, in the smallest unit of `currency` |
| `fee.currency` | string | no | Currency of the fee |
| `fee.exchangeRate` | number | yes | The payment service's rate, when the currency is not `MAD` |
| `createdAt` | string (UTC time) | no | When it was created |
| `updatedAt` | string (UTC time) | no | When it last changed |

```json
{
  "id": "6b2e446430a1b2a0d4b9fdf9",
  "purpose": "BOOKING",
  "purposeId": "6b2e446430a1b2a0d4b9fdf8",
  "clientId": "5eed00020000000000000001",
  "provider": "fake",
  "providerIntentId": "fake_pi_6b2e446430a1b2a0d4b9fdfa",
  "amount": 30000,
  "currency": "MAD",
  "captureMethod": "MANUAL",
  "status": "PARTIALLY_REFUNDED",
  "captureBefore": "2027-01-01T10:24:36.334Z",
  "amountCaptured": 30000,
  "capturedAt": "2026-12-25T10:24:37.112Z",
  "amountRefunded": 10000,
  "refundable": 20000,
  "refunds": [
    {
      "id": "fake_re_6b2e446630a1b2a0d4b9fe11",
      "amount": 10000,
      "reason": "La visite a commencé avec une heure de retard.",
      "at": "2026-12-25T10:24:38.273Z"
    }
  ],
  "failureReason": null,
  "fee": null,
  "createdAt": "2026-12-25T10:24:36.304Z",
  "updatedAt": "2026-12-25T10:24:38.274Z"
}
```

## Endpoints

| Endpoint | What it does |
|---|---|
| [`GET /api/admin/payments`](#get-apiadminpayments) | The payments, newest first. |
| [`GET /api/admin/payments/{id}`](#get-apiadminpaymentsid) | One payment. |

### `GET /api/admin/payments`

The payments, newest first.

| | |
|---|---|
| Who may call it | Staff with the permission `PAYMENTS_VIEW` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Query parameters**

| Name | Type | Required | Default | Allowed values / limits | Meaning |
|---|---|---|---|---|---|
| `status` | string (one of) | no | none | see [statuses](#statuses) | One status |
| `purpose` | string (one of) | no | none | `BOOKING`, `ORDER` | What they pay |
| `purposeId` | string | no | none | a valid id (24 hexadecimal characters) | The booking's id, or the checkout's `checkoutId` |
| `page` | integer | no | 1 | ≥ 1 | Page number |
| `limit` | integer | no | 20 | 1 to 100 | Entries per page |

**Example request**

```http
GET /api/admin/payments?purpose=BOOKING&status=PARTIALLY_REFUNDED&limit=1 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[]` | object | no | One entry of the list: [a payment](#a-payment) |
| `meta` | object | no | Paging: `total`, `page`, `limit`, `pages` ([basics.md](basics.md)) |

```json
{
  "success": true,
  "data": [
    {
      "id": "6b2e446430a1b2a0d4b9fdf9",
      "purpose": "BOOKING",
      "purposeId": "6b2e446430a1b2a0d4b9fdf8",
      "clientId": "5eed00020000000000000001",
      "provider": "fake",
      "providerIntentId": "fake_pi_6b2e446430a1b2a0d4b9fdfa",
      "amount": 30000,
      "currency": "MAD",
      "captureMethod": "MANUAL",
      "status": "PARTIALLY_REFUNDED",
      "captureBefore": "2027-01-01T10:24:36.334Z",
      "amountCaptured": 30000,
      "capturedAt": "2026-12-25T10:24:37.112Z",
      "amountRefunded": 10000,
      "refundable": 20000,
      "refunds": [
        {
          "id": "fake_re_6b2e446630a1b2a0d4b9fe11",
          "amount": 10000,
          "reason": "La visite a commencé avec une heure de retard.",
          "at": "2026-12-25T10:24:38.273Z"
        }
      ],
      "failureReason": null,
      "fee": null,
      "createdAt": "2026-12-25T10:24:36.304Z",
      "updatedAt": "2026-12-25T10:24:38.274Z"
    }
  ],
  "meta": { "total": 1, "page": 1, "limit": 1, "pages": 1 }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `REQUEST_MALFORMED` | A query parameter has the wrong type or an unknown value | A generic error: it is a bug in the app |
| 400 | `VALIDATION_ERROR` | A filter (an id that is not a valid id included) or the paging is wrong: `details.fields` names it | A bug in the app: send only ids the API gave; show a generic error |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |

**Paging and sorting:** paged with `page` and `limit`; newest first.

### `GET /api/admin/payments/{id}`

One payment.

| | |
|---|---|
| Who may call it | Staff with the permission `PAYMENTS_VIEW` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The payment |

**Example request**

```http
GET /api/admin/payments/6b2e446430a1b2a0d4b9fdf9 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a payment](#a-payment) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446430a1b2a0d4b9fdf9",
    "purpose": "BOOKING",
    "purposeId": "6b2e446430a1b2a0d4b9fdf8",
    "status": "PARTIALLY_REFUNDED",
    "amount": 30000,
    "refundable": 20000,
    "…": "the other fields, as above"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such payment | Back to the list |

**Paging and sorting:** not a list.

## What the frontend must build

- **Screens:** the list with its filters, one payment with its refunds and fee.
- **States:** loading, empty, error (with a retry), success; no result.
- **Translation keys** (every language of the app: landing and partner-dash fr, en, ar;
  admin-dash fr, en): the shared error texts of [basics.md](basics.md), and the texts of the
  screens, including one text per status. Suggested names: `PAYMENT.ERROR.<CODE>` and `PAYMENT.<KEY>`.
- **Rules to respect:** link to the booking or the orders it pays; never offer a refund button here.

## What changed for existing screens

2026-12-28 (P3.3): the new field `capturedAt`. Show it beside `createdAt`, which is when the client started to pay.

2026-12-26 (P1.15): `purposeId` that is not a valid id answers `400 VALIDATION_ERROR` (`details.fields.purposeId`),
no longer `500`. Nothing to change in the app.
