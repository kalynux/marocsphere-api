# Payments — Stripe, the webhook, the fake, admin

Step 3.12 (ADR-002 D-7, D-49, D-67). Source: `modules/payments/`. Shared rules (envelope, errors,
roles): [../README.md](../README.md).

A payment belongs to what is paid for: today a **booking** ([bookings](../bookings/README.md)),
with checkout (3.13) an **order**. A frontend never creates or changes a payment directly: it
books, then confirms the payment with the `clientSecret` the booking returned. Everything else
happens on the server.

| Endpoint | Who | What |
|---|---|---|
| `POST /api/webhooks/stripe` | Stripe only (signed) | Stripe tells what the client did |
| `POST /api/public/fake-payments/confirm` | anyone, with the fake provider only | Pay without Stripe ([bookings](../bookings/README.md#paying)) |
| `GET /api/admin/payments?status=&purpose=&purposeId=&page=&limit=` | `PAYMENTS_VIEW` | Every payment, newest first |
| `GET /api/admin/payments/{id}` | `PAYMENTS_VIEW` | One payment |

Refunds are made on what was paid for (`POST /api/admin/reservations/{id}/refund`), so the booking
and the provider's earning stay in step.

## The two providers

The server runs with one, set by `PAYMENT_PROVIDER`:

| | `stripe` | `fake` |
|---|---|---|
| Money | real (or Stripe's test mode in staging) | none |
| The client pays on | Stripe's Payment Element, with `clientSecret` | a pretend form calling `/api/public/fake-payments/confirm` |
| The server learns it by | the signed webhook, seconds later | the confirm call itself |
| Production | required, with a live key (`sk_live_…`) | refused at start-up |

The fake builds the very event Stripe would send and runs it through the same handler, so a
flow tried with the fake behaves the same with Stripe.

## The payment's life

| `status` | Means |
|---|---|
| `REQUIRES_PAYMENT` | Waiting for the client |
| `AUTHORIZED` | The card is held (bookings are captured only when the provider accepts); `captureBefore` says until when |
| `CAPTURED` | Charged |
| `PARTIALLY_REFUNDED` / `REFUNDED` | Charged, then part or all given back |
| `CANCELLED` | Released, or never paid: nothing was charged |
| `FAILED` | Declined: `failureReason` says why (Stripe's message) |

A booking is held by **manual capture**: Stripe keeps the card authorised for up to 7 days
(`captureBefore` comes from Stripe), so a provider who never answers costs the client nothing.

## The webhook (for whoever sets up Stripe)

In Stripe's dashboard, **Developers → Webhooks → Add endpoint**:

- URL: `https://api.marocsphere.com/api/webhooks/stripe`
- Events: `payment_intent.amount_capturable_updated`, `payment_intent.payment_failed`,
  `payment_intent.canceled`, `charge.refunded`, `charge.dispute.created`
- Copy its **signing secret** (`whsec_…`) into `STRIPE_WEBHOOK_SECRET`.

| Event | What the server does |
|---|---|
| `payment_intent.amount_capturable_updated` | The card is held: the booking waits for the provider (`AWAITING_CONFIRMATION`) |
| `payment_intent.payment_failed` | Declined: the booking ends (`EXPIRED`) |
| `payment_intent.canceled` | Abandoned: the same; one the server cancelled itself changes nothing |
| `charge.refunded` | A refund made **in Stripe's dashboard** is recorded (the server's own refunds are already counted), and the provider's earning follows |
| `charge.dispute.created` | Logged as an error for the team: answer disputes in Stripe's dashboard for now |
| anything else, or a payment the API does not know | ignored (`200`) |

- Every event is checked against `Stripe-Signature` (HMAC-SHA256, at most 5 minutes old):
  otherwise `400 WEBHOOK_SIGNATURE_INVALID`, and Stripe retries.
- Each event id is handled **once**: a replay answers `200` with `"result": "DUPLICATE"`. Event
  ids are kept 45 days.
- The answer is `{ "result": "PROCESSED" | "IGNORED" | "DUPLICATE" }`. A `5xx` makes Stripe try
  again later (for up to 3 days); handling an event twice is safe.

Stripe's fee on each capture is recorded on the payment (`fee`: amount, currency and, for a
payment in another currency, Stripe's `exchangeRate`), for the accounts (D-45).

## Admin

`GET /api/admin/payments` filters on `status`, `purpose` (`BOOKING`) and `purposeId` (the
booking's id). Each entry:

```json
{
  "id": "…", "purpose": "BOOKING", "purposeId": "…", "clientId": "…",
  "provider": "stripe", "providerIntentId": "pi_3Q…", "amount": 40000, "currency": "MAD",
  "captureMethod": "MANUAL", "status": "PARTIALLY_REFUNDED", "captureBefore": "2026-12-29T10:00:00Z",
  "amountCaptured": 40000, "amountRefunded": 10000, "refundable": 30000,
  "refunds": [ { "id": "re_3Q…", "amount": 10000, "reason": "Late start", "at": "2026-12-23T11:00:00Z" } ],
  "failureReason": null,
  "fee": { "amount": 1290, "currency": "MAD", "exchangeRate": null },
  "createdAt": "…", "updatedAt": "…"
}
```

The client secret is never shown. `PAYMENTS_VIEW`: ADMIN and above, and ADMIN_DATA, by default.

| Status | When |
|---|---|
| `403 AUTH_FORBIDDEN` | `PAYMENTS_VIEW` is missing |
| `404 NOT_FOUND` | No payment with this id |
