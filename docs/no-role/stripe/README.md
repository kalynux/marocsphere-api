# The Stripe webhook

`POST /api/webhooks/stripe`: Stripe tells the server what happened to a payment. Only Stripe calls it.
Without it no booking or order is ever seen as paid.

It exists only when `PAYMENT_PROVIDER=stripe`; otherwise the address answers `404`. With
`PAYMENT_PROVIDER=fake`, `POST /api/public/fake-payments/confirm` builds the same events and runs the
same code.

## Setting it up

In Stripe's dashboard, **Developers → Webhooks → Add endpoint**:

- **URL:** `https://api.marocsphere.com/api/webhooks/stripe`
- **Events:** the six of the table below
- **Signing secret** (`whsec_…`): into `STRIPE_WEBHOOK_SECRET`

On a developer's computer, `stripe listen --forward-to localhost:8080/api/webhooks/stripe` sends the
events and prints a secret to use.

## The request

| | |
|---|---|
| Authentication | The `Stripe-Signature` header: HMAC-SHA256 of the raw body with the signing secret, at most 5 minutes old |
| Body | Stripe's event, as Stripe sends it. The server reads `id`, `type` and `data.object` |

## What each event does

| `type` | What the server does |
|---|---|
| `payment_intent.amount_capturable_updated` | The card is held: the booking becomes `AWAITING_CONFIRMATION` |
| `payment_intent.succeeded` | A checkout was paid: its orders become `TO_SHIP`. For a booking it repeats the server's own charge and changes nothing |
| `payment_intent.payment_failed` | Declined: the booking becomes `EXPIRED`, or the checkout's orders `CANCELLED` |
| `payment_intent.canceled` | Given up: the same. One the server cancelled itself changes nothing |
| `charge.refunded` | A refund made in Stripe's dashboard is recorded, and the earning follows. The server's own refunds are already counted. On a checkout of several orders it is logged as an error: the team must record it on the right order |
| `charge.dispute.created` | Logged as an error: disputes are answered in Stripe's dashboard |
| any other, or a payment the server does not know | Nothing |

Paid too late: a card held after the booking's payment time ran out is released at once (the booking is
`EXPIRED`), and a payment for a checkout whose orders are already cancelled is refunded in full.

## The answer

```json
{ "success": true, "data": { "result": "PROCESSED" } }
```

| Status | `result` or `error.code` | When |
|---|---|---|
| 200 | `PROCESSED` | The event was handled |
| 200 | `IGNORED` | Nothing to do |
| 200 | `DUPLICATE` | This event `id` was already handled: nothing was done again. Ids are kept 45 days |
| 400 | `WEBHOOK_SIGNATURE_INVALID` | The signature is missing, wrong or older than 5 minutes. Check `STRIPE_WEBHOOK_SECRET` |
| 400 | `REQUEST_MALFORMED` | The signed body is not JSON, or has no `id` |
| 409 | `CONFLICT` | The payment, the booking or the order changed at the same moment |
| 500, 503 | any | It could not be handled now |

After anything but a `200`, Stripe sends the event again, for up to 3 days. Handling one twice is safe.
