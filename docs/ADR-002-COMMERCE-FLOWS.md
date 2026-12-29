# ADR-002 — Commerce flows: bookings, cart, orders, payments, shipping, payouts

**Date:** 2026-12-22
**Status:** **Accepted** 2026-12-22 (plan D-42). Q-20 → D-43, Q-21 → D-44, Q-22 → D-45, Q-23 → D-46: all as recommended at the end of this file.
**Scope:** marocsphere-api modules 3.5 (reservations + orders), 3.11 (cart), 3.12 (payments),
3.13 (shipping), and the commerce fields of `products` / `experiences` / `guides`.
**Answers:** task **2.4** of [RESTRUCTURE-PLAN.md](restructure/RESTRUCTURE-PLAN.md)
**Builds on:** [ADR-001](ADR-001-MONGO-DATA-MODEL.md) (accepted): ids, money in minor units +
`currency`, camelCase, indexes by migration.

---

## Context

The legacy system had no working commerce. Orders could be listed but never created, and
reservations moved through statuses with no payment. D-35 says to design it fresh, from the
decisions and from wi-mall's jovi-mall modules (`booking`, `cart`, `orders`, `payments`,
`shipments`, `earnings`). The decisions this ADR has to satisfy:

| | Decision |
|---|---|
| Two ways to buy | **Order**: a product is bought and **delivered**. **Booking**: the client goes to the workshop to make it with the artisan (D-17). |
| Bookings | The provider sets slots, the client books inside one, the provider confirms (D-23). The same flow for experiences and guides (D-34). |
| Booking payment | The card is **authorised at booking and captured on confirmation**. A rejection or no answer releases it (D-28). |
| Cart | Products from several artisans; checkout **splits it into one order per artisan** (D-22). |
| Payment | Stripe, online only (D-20), on the owner's **Hong Kong** company account (D-26), **in MAD** (D-39). |
| Shipping | Carrier APIs. **DHL first**, behind one interface. Morocco + international (D-21, D-27). |
| Payouts | The platform collects everything and pays artisans and guides outside Stripe. **5 % commission** from `PLATFORM_COMMISSION_PERCENT`, recorded per sale (D-31). |
| Products | Draft → publish / unpublish (D-24). |

### Facts checked on 2026-12-22 (they shape the design)

- **Card authorisations last 7 days** when the client starts the payment online (Visa and
  Mastercard). Visa gives only 5 days for merchant-initiated ones. Stripe returns the exact
  deadline per payment as `capture_before`, so the design **reads that field** instead of
  assuming 7 days. Longer holds ("extended authorisation", up to ~30 days) exist only for
  some merchant categories. We don't rely on them.
  ([Stripe: place a hold](https://docs.stripe.com/payments/place-a-hold-on-a-payment-method),
  [extended authorisation](https://docs.stripe.com/payments/extended-authorization))
- **MAD is a Stripe presentment currency**, but availability depends on the account's
  country, so it is **to confirm for the Hong Kong account** before 3.12
  ([Stripe currencies](https://docs.stripe.com/currencies)). The account settles in HKD (or USD),
  so every MAD charge is converted, and Stripe charges for that conversion (see Q-22).
- **DHL Express MyDHL API** offers rating (quotes), shipment creation (label + invoice), pickup
  booking and tracking. Tracking is **pull**. Push updates come from a separate product (*Shipment
  Tracking – Unified – Push*), to confirm for Express customers
  ([MyDHL API](https://developer.dhl.com/express),
  [tracking push](https://developer.dhl.com/api-reference/shipment-tracking-unified-push)).

---

## D-1 · What can be bought: three "offerings"

Everything bookable is an **offering**, so one booking engine serves all three (D-34):

| Offering | Lives on | Price | Capacity per slot | Duration |
|---|---|---|---|---|
| `WORKSHOP` | a product's `workshop` option (D-17) | per person | `maxParticipants` (shared slot) | fixed, `durationMinutes` |
| `EXPERIENCE` | an experience | per person | `maxParticipants` (shared slot) | fixed, `durationMinutes` |
| `GUIDE` | the guide's `privateTour` option | per hour, `minHours` | **1**: the guide is booked exclusively | chosen by the client, whole hours, within one slot |

And one thing that is **ordered**: a product's `sale` option.

A product can have `sale`, `workshop`, or both. A product with **neither cannot be published**.

```
products.sale      = { enabled, price, stock, weightGrams, lengthCm, widthCm, heightCm,
                       customs? { hsCode, description, material, countryOfOrigin } }   # P2.2, D-97
products.workshop  = { enabled, pricePerPerson, durationMinutes, maxParticipants,
                       minNoticeHours, description?, meetingAddress? }
experiences        + { pricePerPerson, durationMinutes, maxParticipants, minNoticeHours }
guides.privateTour = { enabled, pricePerHour, minHours, maxHours, minNoticeHours }
```

All prices are integers in MAD minor units (ADR-001 D-1). `currency` is always `MAD` (D-39).
Weight and dimensions are **required to enable `sale`**, because DHL prices on them (D-6).

## D-2 · When an offering can be booked: weekly rules + blocked dates

Like jovi-mall's `availability_rules`. A provider describes a **week**, not every slot:

**`availability_rules`**: one document per offering.

| Field | Notes |
|---|---|
| **offeringType**, **offeringId** | unique together |
| **providerType**, **providerId** | `ARTISAN` / `GUIDE` + the profile id (for "my bookings") |
| **timezone** | `Africa/Casablanca`. Stored, so a rule never depends on the server's clock. |
| **weekly** | `[{dayOfWeek: 1, start: "09:00", end: "13:00"}, …]`, 0 = Sunday |
| blockedDates | `["2027-01-14", …]`: holidays, days off |
| active | `false` hides every slot without deleting the rules |

**Slots are computed, never stored.** For a fixed-duration offering, the rule's window is cut into
consecutive slots of `durationMinutes`: 09:00–13:00 with 2 h gives 09:00 and 11:00. For `GUIDE`,
the window itself is the slot and the client chooses how many hours inside it.
A slot is **offered** only if it starts at least `minNoticeHours` from now (default 24 h, so the
provider has time to confirm) and less than 90 days ahead.

**Seats** live in a small collection updated atomically:

**`slot_occupancy`**: `{offeringType, offeringId, startAt, seatsTaken, capacity}`, unique on
`(offeringType, offeringId, startAt)`. A booking takes seats with one conditional update
(`seatsTaken + n <= capacity`). Two clients can never take the last seat together, with no
transaction and no lock. Cancelling, rejecting or expiring a booking gives the seats back.
For `GUIDE`, every booked hour range blocks the guide's overlapping slots (capacity 1).

> **As built (3.5, D-54, D-55).** `slot_occupancy` was **not** built. The owner decided that a
> provider gives one session at a time across all their offerings (D-54), which one counter per
> slot of one offering cannot enforce. Instead every booking runs in a MongoDB transaction that
> first writes the provider's document in `provider_locks`, then counts the provider's active
> bookings at that time, then inserts: two bookings of one provider conflict, and the loser
> retries and sees the winner. Seats are counted from `reservations`. The rule has no `active`
> field (an empty week closes bookings), windows sit on a quarter-hour grid, a private tour starts
> on the hour or half hour, and the notice is at least 3 h (the provider must answer 2 h before
> the start).

## D-3 · Bookings (`reservations`)

The collection keeps the name `reservations`, matching the API paths already in the inventory.

### Status machine

```
                   client pays (card authorised)            provider accepts → capture
  PENDING_PAYMENT ───────────────────────────► AWAITING_CONFIRMATION ──────────────► CONFIRMED
        │                                          │        │                          │    │
        │ payment fails / 30 min                   │        │ confirmBy passes          │    │ session over
        ▼                                          ▼        ▼                          │    ▼
     EXPIRED                                  REJECTED   EXPIRED                       │  COMPLETED ─ or ─ NO_SHOW
                                     (authorisation released, seats returned)           │
                                                                                        ▼
                                                                    CANCELLED (client or provider; refund per Q-21)
```

| Status | Money | Seats |
|---|---|---|
| `PENDING_PAYMENT` | PaymentIntent created with **manual capture**; nothing authorised yet | **held** for 30 min |
| `AWAITING_CONFIRMATION` | authorised, not charged | held |
| `CONFIRMED` | **captured**: the client is charged now | held |
| `COMPLETED` | earning created (D-8) | — |
| `NO_SHOW` | kept: the client did not come; earning created | — |
| `REJECTED`, `EXPIRED` | authorisation **cancelled**, nothing charged | returned |
| `CANCELLED` | refunded per the cancellation policy (Q-21) | returned |

**The confirmation deadline**, `confirmBy`, is the earliest of:
- booking time + **48 h** (`BOOKING_CONFIRM_HOURS`);
- Stripe's `capture_before` − **12 h** (safety margin);
- slot start − **2 h**.

A worker expires every booking past `confirmBy`, cancels its authorisation, frees the seats and
notifies both sides. This is how D-28's "before the 7 days" is guaranteed: it never relies on
the 7 days.

**Who may do what:**

| Action | Who | From → to |
|---|---|---|
| book | client | — → `PENDING_PAYMENT` → (Stripe webhook) `AWAITING_CONFIRMATION` |
| accept | the artisan or guide who owns the offering | `AWAITING_CONFIRMATION` → `CONFIRMED` (capture) |
| reject (reason required) | the same | `AWAITING_CONFIRMATION` → `REJECTED` |
| cancel | client | `AWAITING_CONFIRMATION` → `CANCELLED` (release, no charge) · `CONFIRMED` → `CANCELLED` (refund per Q-21) |
| cancel | provider | `CONFIRMED` → `CANCELLED` (**always a full refund**) |
| complete / no-show | provider, after the slot ends | `CONFIRMED` → `COMPLETED` / `NO_SHOW` |
| auto-complete | worker, 48 h after the slot ends if the provider did nothing | `CONFIRMED` → `COMPLETED` |

### Fields

| Field | Notes |
|---|---|
| **reference** | short human id, `MS-B-7K2Q9` (shown to both sides, used with support) |
| **offeringType**, **offeringId**, **providerType**, **providerId**, **clientId** | |
| **startAt**, **endAt** | `Instant`. The provider's `timezone` is copied too. |
| **participants** | `WORKSHOP` / `EXPERIENCE`. `GUIDE` uses **hours**. |
| **snapshot** | offering title, unit price, meeting address, duration: copied at booking time |
| **amount**, **currency** | total, minor units, MAD |
| **commissionPercent** | `PLATFORM_COMMISSION_PERCENT` **at booking time** (D-31) |
| **status**, statusHistory[] | `{from, to, at, byUserId?, byRole, reason?}`, like jovi-mall |
| paymentId | → `payments` |
| confirmBy, captureBefore | D-3 |
| clientMessage?, rejectionReason?, cancellationReason? | legacy `message_client`, `motif_refus` |

Indexes: `{reference: 1}` unique · `{clientId: 1, createdAt: -1}` · `{providerType: 1, providerId: 1, status: 1, startAt: 1}` ·
`{status: 1, confirmBy: 1}` (expiry worker) · `{status: 1, endAt: 1}` (auto-complete worker) ·
`{status: 1, startAt: 1}` (session reminders, P2.6).

## D-4 · Cart and checkout

**`carts`**: one per client: `{clientId (unique), items: [{productId, artisanId, quantity, addedAt}]}`.
Prices are **not** stored in the cart. They are read live, so a price change is never hidden.
At most 50 lines. Unpublished or deleted products are flagged in `GET /cart` and refused at checkout.

*As built (3.11, D-66):* the cart answers grouped per artisan, lines flagged `AVAILABLE`,
`NOT_ENOUGH_STOCK`, `OUT_OF_STOCK` or `UNAVAILABLE`; quantity 1–99 and at most the stock;
`POST /api/client/cart/merge` hands over a visitor's browser cart at sign-in. Checkout (below) is
built with 3.12 and 3.13.

**Checkout, in two calls:**

1. **Quote**: `POST /api/client/checkout/quote {addressId}`. The cart is grouped **per artisan**.
   For each group: items subtotal + a **DHL quote** for one parcel from the artisan's pickup
   address to the client's address (D-6). Returns the groups, the total, and a `quoteId` valid
   for 15 min (`checkout_quotes` collection, TTL index).
2. **Pay**: `POST /api/client/checkout {quoteId}`. One step:
   - **reserves stock** with conditional updates (`sale.stock >= qty`), and fails cleanly with
     `CART_OUT_OF_STOCK` naming the product;
   - creates **one order per artisan** (`AWAITING_PAYMENT`) under one `checkoutId`;
   - creates **one** PaymentIntent for the total, **automatic capture**. The client pays once.
   - returns Stripe's `clientSecret`.

   The `payment_intent.succeeded` webhook marks all its orders `PAID`. If payment fails, or
   nothing happens for 30 min (`CHECKOUT_EXPIRY_MINUTES`), a worker cancels the orders and
   **puts the stock back**. The cart is emptied only once payment succeeds.

> **As built (3.13, D-68).** As above, with these details. The quote stores each artisan's lines
> and prices; checkout refuses `CHECKOUT_QUOTE_STALE` when the cart, a price or a product changed,
> and `CHECKOUT_QUOTE_EXPIRED` after `CHECKOUT_QUOTE_MINUTES`. A group the carrier cannot serve
> is answered with a `problem` (`NO_PICKUP_ADDRESS`, or `NO_EXPORT` for an address abroad and an
> artisan who is not `exportEligible`) and no `quoteId`. One transaction marks the quote used,
> takes the stock (`sale.stock >= qty`; the loser gets `CART_NOT_ENOUGH_STOCK`, the code the cart
> already uses) and writes the orders; then the payment is created (`purpose: ORDER`,
> `purposeId` = the checkout id, idempotency key `order-<checkoutId>`). If that fails, the orders
> are deleted, the stock and the quote are given back, and the client gets `PAYMENT_UNAVAILABLE`.
> The same quote sent again answers the same checkout. A paid checkout takes exactly what was
> ordered out of the cart (what the client added meanwhile stays); a checkout paid after it was
> cancelled is refunded in full at once.

## D-5 · Orders

One order = one artisan = one parcel. Two status fields, as the plan's mapping says (and as
jovi-mall separates payment and fulfilment):

**`status`** (fulfilment):

```
AWAITING_PAYMENT ─► TO_SHIP ─► SHIPPED ─► DELIVERED
       │               │           │
       ▼               ▼           ▼
   CANCELLED       CANCELLED   DELIVERY_FAILED ─► RETURNED
```

**`paymentStatus`**: `PENDING · PAID · PARTIALLY_REFUNDED · REFUNDED · FAILED`.

- `TO_SHIP`: paid. The artisan must ship within **5 days** (`ORDER_SHIP_DAYS`). Past that, a
  worker cancels the order and refunds it in full, and support is notified. *Whether the artisan
  must first accept the order is Q-20.*
- `SHIPPED`: the artisan pressed **Ship**. The API created the DHL shipment and the label is
  ready (D-6).
- `DELIVERED`: from DHL tracking. This starts the earnings hold (D-8), like jovi-mall's
  "the hold starts at delivery".
- `CANCELLED`: by the client while `TO_SHIP` (full refund), by the artisan while `TO_SHIP`
  (full refund), by an admin at any point (refund amount chosen), or by a worker.

**Fields:** `reference` (`MS-O-…`), `checkoutId`, `clientId`, `artisanId`,
`items: [{productId, name, unitPrice, quantity, imageKey}]` (**snapshots**, so a later price
change never rewrites an order), `itemsSubtotal`, `shippingFee`, `total`, `currency`,
`commissionPercent` (at checkout, D-31), `shippingAddress` (snapshot), `status`, `paymentStatus`,
`statusHistory[]`, `shipmentId?`, `shipBy`, `paidAt?`, `deliveredAt?`, `cancellation?`.
Indexes: `{reference: 1}` unique · `{clientId: 1, createdAt: -1}` · `{artisanId: 1, status: 1, createdAt: -1}` ·
`{checkoutId: 1}` · `{status: 1, shipBy: 1}` (ship-deadline worker).

**Client addresses** are embedded in `clients.addresses[]` (≤ 10):
`{id, fullName, phone, line1, line2?, city, postalCode?, countryCode, isDefault}`.
**Artisans** get one `pickupAddress` (same shape) on their profile. It is required to enable `sale`.

> **As built (3.13, D-68).** As above, with: `paymentStatus` also `CANCELLED` (never paid,
> nothing charged); `artisanUserId` and `clientUserId` kept for notifications;
> `refundedAmount` and `refunds[]` per order (one payment covers every order of a checkout);
> `cancellationReason` + `cancelledBy`; `shipping {carrier, service, estimatedDays,
> international}` as quoted; items also keep weight and box size so the parcel is booked as
> priced. An unpaid order is not shown to the artisan. Cancelling is `TO_SHIP` only, for the
> client, the artisan (with a reason) and staff (`ORDERS_CANCEL`, optionally a smaller refund);
> afterwards staff refund a damaged or lost parcel without moving the order (`ORDERS_REFUND`,
> D-44). `DELIVERY_FAILED` may still become `DELIVERED`. A pick-up address is **not** required to
> enable `sale` (3.2 did not make it so): an artisan without one cannot be checked out
> (`NO_PICKUP_ADDRESS`), so they notice before a client pays. When a client closes their account,
> the name, phone and street are removed from their orders that are done; an order still on its
> way keeps them until it is done.

## D-6 · Shipping (module 3.13)

One interface, DHL first (D-27):

```java
interface ShippingCarrier {
  Quote quote(Parcel parcel, Address from, Address to);          // checkout
  CreatedShipment create(Parcel parcel, Address from, Address to, Order order);  // label + tracking no.
  List<TrackingEvent> track(String trackingNumber);              // polled
  void requestPickup(...);                                       // optional per carrier
}
```

- **The platform's DHL account** pays DHL. The client pays the quoted `shippingFee` at checkout,
  and **no commission is taken on shipping** (pass-through).
- **Ship**: the artisan confirms the parcel's weight and size (pre-filled from the product). The
  API creates the shipment, stores the **label PDF in R2**, books a **DHL pickup** at the
  artisan's address and returns the label to print.
- **International**: DHL needs a commercial invoice (the API generates it from the order lines).
  **Duties and import taxes are paid by the recipient on delivery** (DHL's DAP terms), and
  checkout says so clearly. Paying them for the client (DDP) is a later option.
- **Tracking**: a worker polls DHL for every active shipment every **2 h**, maps DHL's events to
  `LABEL_CREATED · PICKED_UP · IN_TRANSIT · OUT_FOR_DELIVERY · DELIVERED · EXCEPTION · RETURNED`,
  appends them to the shipment and updates the order. If DHL's push service is confirmed for
  Express, `POST /api/webhooks/dhl` is added and polling becomes the backstop.

**`shipments`**: `{orderId (unique), carrier: "DHL", trackingNumber, service, labelKey,
invoiceKey?, parcel {weightGrams, dims}, quotedFee, carrierCost?, status, events[], pickup?,
lastPolledAt}`. Indexes: `{orderId: 1}` unique · `{carrier: 1, trackingNumber: 1}` unique ·
`{status: 1, lastPolledAt: 1}` (poller).

> **As built (3.13, D-68).** The interface is `quote`, `create` (which books the pick-up too) and
> `track`; only the **fake** carrier exists (D-49), and production refuses to start with it
> until the DHL account exists. The fake prices on the larger of the real and the volume weight
> (Morocco 35 MAD up to 1 kg + 10 MAD per started kg; abroad 250 MAD + 80 MAD), and tells a
> tracking story one step every `FAKE_SHIPPING_STEP_MINUTES`, ending as `FAKE_SHIPPING_RESULT`
> says. **Labels are not in R2**: they carry the client's name, address and phone, and R2 serves
> public URLs; they are kept in a private collection, `shipping_labels` (bytes, TTL 90 days), and
> served only to the order's artisan. A shipment keeps the places (`from`, `to`: country, city,
> postcode) but not the people. Staff may ask the carrier
> again at once (`POST /api/admin/shipments/{id}/refresh`, `SHIPMENTS_MANAGE`).

> **The commercial invoice (launch plan P2.2, D-97).** `create` also receives the items (name, quantity, unit value, currency,
> weight, customs data) and answers a commercial invoice for a parcel that crosses a border. It is kept beside the label, in the
> same private document, and downloaded by the order's artisan. The fake makes a sample. A quote to an address abroad answers
> `NO_CUSTOMS_DATA` for a product without its customs data; the order's items keep a copy of it.

## D-7 · Payments (module 3.12)

- **Stripe PaymentIntents** with the **Payment Element** (cards, Apple Pay, Google Pay) in
  `landing`. **Orders**: `capture_method: automatic`. **Bookings**: `capture_method: manual` (D-28).
- **Webhooks are the source of truth**, never the browser's redirect: `POST /api/webhooks/stripe`,
  signature-checked with `STRIPE_WEBHOOK_SECRET`. A new public prefix, `/api/webhooks/**`, is
  added to `SecurityConfig`: open to anyone, but each handler verifies the sender.
- **Idempotency**: every Stripe call carries an idempotency key derived from our record
  (`checkout-<checkoutId>`, `booking-<id>-capture`). Every webhook event is stored once
  (`payment_webhook_events`, unique `eventId`, **TTL 45 days**, like jovi-mall). A replayed
  event changes nothing.
- **Refunds** go through Stripe's Refund API against the original PaymentIntent (partial
  allowed) and are recorded on the payment. A refund on a delivered order or a completed
  booking **reverses the matching earning** (D-8).

**`payments`**: `{purpose: CHECKOUT | BOOKING, checkoutId? | reservationId?, clientId,
stripePaymentIntentId (unique), amount, currency, captureMethod, status (REQUIRES_PAYMENT ·
AUTHORIZED · CAPTURED · CANCELLED · FAILED · PARTIALLY_REFUNDED · REFUNDED), captureBefore?,
amountCaptured, amountRefunded, refunds: [{stripeRefundId, amount, reason, byUserId, at}]}`.

> **As built for bookings (3.5, D-55).** `purpose: BOOKING` + `purposeId` (the reservation; an
> order's checkout from 3.12), and `provider` + `providerIntentId` instead of
> `stripePaymentIntentId`, so the fake (D-49) and Stripe share one shape. Refunds are
> `{id, amount, reason, at}`. The provider sits behind `PaymentProvider`; until Stripe, the fake
> answers `POST /api/public/fake-payments/confirm`, and production refuses it.
>
> **As built (3.12, D-67).** Stripe over its REST API (the JDK's HTTP client, no SDK), selected
> by `PAYMENT_PROVIDER=stripe`; the webhook verifies `Stripe-Signature` (5 minutes) and stores each
> event once (`payment_webhook_events`, id = Stripe's event id, TTL 45 days). Handled:
> `payment_intent.amount_capturable_updated` (held), `payment_failed`, `canceled`,
> `charge.refunded` (a dashboard refund is recorded) and `charge.dispute.created` (logged; disputes
> are answered in Stripe's dashboard for now). The fake builds the same events and runs them
> through the same handler. The payment keeps `capturedAt`, the day of the charge (P3.3, D-91). Idempotency keys: `booking-<reservationId>`, `order-<checkoutId>` (3.13), `capture-<intent>`,
> `cancel-<intent>`, `refund-<paymentId>-<n>`. Stripe's fee is stored on the payment at capture
> (`fee`, D-45). Production refuses the fake and `sk_test_` keys. Admin refunds go through the
> booking (`POST /api/admin/reservations/{id}/refund`), not through the payment. Order payments
> (`capture_method: automatic`, `purpose: ORDER`) come with checkout (3.13).
>
> **As built (3.13, D-68).** `purpose: ORDER`, `purposeId` = the checkout id, automatic capture.
> `payment_intent.succeeded` records the charge and its fee (read from the charge's balance
> transaction) and tells the orders module; for a held booking it repeats our own capture and
> changes nothing. A declined card now also **cancels the intent** at Stripe (bookings too), so a
> second try on Stripe's form cannot charge a booking or checkout that is already over; one that
> succeeds anyway is recorded, and the checkout refunds it. A dashboard refund on a checkout with
> one order is recorded on that order; with several, it is logged as an error for the team to
> record by hand. Order refunds go through `POST /api/admin/orders/{id}/refund`.

## D-8 · Earnings and payouts (D-31)

The platform holds the money, so the API keeps a **ledger of what it owes** each artisan and
guide. This is the shape of jovi-mall's earnings allocations (`held → released → reversed`) and
payout requests.

**`earnings`**: one per paid order and per completed booking.

| Field | Notes |
|---|---|
| beneficiaryType, beneficiaryId | `ARTISAN` / `GUIDE` |
| source | `{type: ORDER \| RESERVATION, id, reference}` (unique) |
| gross | order: `itemsSubtotal` (shipping excluded) · booking: `amount` |
| commissionPercent | **copied from the order / booking**, never read from env again |
| commission | `round(gross × commissionPercent / 100)`, half-up, in minor units |
| net | `gross − commission − refunded part` |
| status | `HELD` → `RELEASED` (on `holdUntil`) → `PAID` (in a payout) · or `REVERSED` (refunded) |
| holdUntil | delivery (or session end) + **7 days** (`EARNINGS_HOLD_DAYS`) |
| payoutId? | |

**`payouts`**: an admin pays an artisan or guide by **bank transfer** outside Stripe, then
records it: `{beneficiaryType, beneficiaryId, earningIds[], amount, currency, method:
BANK_TRANSFER, bankReference, status (PENDING · PAID · FAILED), createdByUserId, paidAt?}`.
Creating a payout locks its `RELEASED` earnings, and marking it `PAID` moves them to `PAID`, both
in one transaction (the replica set allows it).

**Bank details** (`payoutAccount: {holderName, bankName, rib}`) live on `artisans` / `guides`.
They are entered by the beneficiary, shown **masked** to everyone, and shown in full only on the
admin payout screen. Any change notifies the beneficiary by email, which catches account takeover.

> **As built (3.12, D-67).** Earnings are made when a **charged** booking closes: `COMPLETED`, but
> also `NO_SHOW` and a late `CANCELLED` (the client was not refunded, so the provider keeps the
> money, less the commission). `source` is `{type: BOOKING | ADJUSTMENT, id}`; `gross` is what was
> charged minus what was refunded. A refund lowers an earning not yet in a payout (`REVERSED` at
> zero); once in a payout or paid, a negative `ADJUSTMENT` earning (released at once) is deducted
> from the next payout. The hold runs from the session's end. Bank details live in their own
> collection, `payout_accounts` (one per artisan or guide, deleted when the account closes), so
> the profiles stay free of them; saving them needs the account's **password**, and the change is
> announced by an **in-app notification** (no email service yet). Payouts take every released
> earning of one beneficiary in one currency when the total is above zero; `MS-P-` reference;
> the full RIB only with `PAYOUTS_MANAGE` (SUPER_ADMIN by default); stored encrypted, its check key
> verified, since launch plan P1.11 (D-81). A job prepares them on the 1st
> and the 15th (D-46); `POST /api/admin/payouts/run` does the same on demand.
>
> **As built (3.13, D-68).** A **delivered** order earns its artisan (`source.type: ORDER`,
> `orderId`): `gross` is the items' price only, held `EARNINGS_HOLD_DAYS` after delivery. A
> refund on the order (cancellation or staff refund) comes **out of the items first**, so it
> lowers the artisan's earning; the platform absorbs the shipping it already paid the carrier.
> After a payout, the same negative adjustment as for bookings (`refund:order:<orderId>:<total>`).

## D-9 · Showing EUR / USD to foreign visitors (D-39)

**`fx_rates`**: `{base: "MAD", rates: {EUR, USD}, source, fetchedAt}`, refreshed **daily** by a
worker from a configurable provider (`FX_RATES_URL`, chosen in 3.12). Bank Al-Maghrib's reference
rates are the natural source. `GET /api/public/fx-rates` serves the latest. The frontend shows
"≈ €13.80" next to the MAD price, **for display only**: the charge is always MAD. Rates older than
72 h are not shown.

> **Not built in 3.12 (D-67).** The rates are for display only and their source is still to pick
> (Bank Al-Maghrib's reference rates are the natural one; how to fetch them is still to check);
> they come with checkout (3.13), where prices are shown next to totals.
>
> **As built (3.13, D-68).** `FX_PROVIDER` picks the source: `none` (no rates, MAD only),
> `fake` (fixed rates, refused in production) or `url`, a feed in ExchangeRate-API's shape at
> `FX_RATES_URL`. Its open endpoint (`https://open.er-api.com/v6/latest/MAD`) needs no key, allows
> commercial use, changes once a day and limits how often it is asked; its terms require the
> credit "Rates By Exchange Rate API", linked, next to the prices, which the endpoint returns as
> `attribution`. Whether Bank Al-Maghrib offers a feed to call was not checked; ExchangeRate-API's
> is documented and free, and another source is one more `FxRateSource`. One document,
> `fx_rates` (`_id: "current"`); an hourly job asks only when the rates are 23 h old.

## D-10 · Background jobs

Spring `@Scheduled` jobs, each guarded by a **MongoDB lock** (ShedLock, Mongo provider), so a
second API copy (deploy/README "replicas: 2") never runs one twice, which is the role jovi-mall's
Redis worker lock plays.

| Job | Every | Does |
|---|---|---|
| expire unpaid checkouts | 5 min | `AWAITING_PAYMENT` > 30 min → cancel orders, put stock back, cancel the PaymentIntent |
| expire unpaid bookings | 5 min | `PENDING_PAYMENT` > 30 min → `EXPIRED`, seats back |
| expire unconfirmed bookings | 5 min | past `confirmBy` → `EXPIRED`, authorisation cancelled, both notified |
| auto-complete bookings | 1 h | `CONFIRMED`, ended > 48 h ago → `COMPLETED` |
| ship deadline | 1 h | `TO_SHIP` past `shipBy` → cancelled + refunded |
| track shipments | 2 h | poll DHL, update shipments and orders |
| release earnings | 1 h | `HELD` past `holdUntil` → `RELEASED` |
| FX rates | daily | refresh `fx_rates` |
| remind about bookings (P2.6) | 5 min | a booking to answer, a session tomorrow (D-90) |
| remind to ship (P2.6) | 1 h | `TO_SHIP`, `shipBy` is near (D-90) |
| invite to review (P2.6) | 1 h | a day after `COMPLETED` or `DELIVERED`, once per client and provider (D-90) |

> **As built (3.5).** The three booking jobs run (ShedLock on MongoDB, collection `shedlock`), only
> in the HTTP API and while `JOBS_ENABLED` is true. An unpaid booking also stops holding its time
> as soon as `paymentDueBy` passes, before the job sweeps it.
>
> **As built (3.12).** "release earnings" runs hourly and also records an earning a booking's event
> missed (bookings closed in the last 3 days). A new job prepares the payouts on the 1st and the
> 15th, 07:00 Africa/Casablanca (D-46).
>
> **As built (3.13).** "expire unpaid checkouts" (5 min), "ship deadline" (1 h), "track shipments"
> (2 h, 200 parcels a run, the least recently asked first) and "FX rates" (hourly, fetching only
> when the rates are 23 h old) run. The earnings catch-up also covers orders delivered in the
> last 3 days.

## D-11 · Configuration added with these modules

`STRIPE_SECRET_KEY`, `STRIPE_WEBHOOK_SECRET`, `DHL_API_KEY`, `DHL_API_SECRET`,
`DHL_ACCOUNT_NUMBER`, `DHL_BASE_URL` (test / production), `FX_RATES_URL`, plus the tunable rules
with the defaults above: `BOOKING_CONFIRM_HOURS=48`, `CHECKOUT_EXPIRY_MINUTES=30`,
`ORDER_SHIP_DAYS=5`, `EARNINGS_HOLD_DAYS=7`. Each comes with its module, fail-fast like the rest
(CLAUDE.md), never all at once.

---

## Endpoints

New paths, grouped by audience. Rows already in the inventory are marked *(inv #n)*.

**Public**
| Method | Path | |
|---|---|---|
| GET | `/api/public/offerings/{type}/{id}/slots?from&to` | available slots with seats left |
| GET | `/api/public/fx-rates` | D-9 |

**Webhooks** (new prefix, signature-checked)
| POST | `/api/webhooks/stripe` · `/api/webhooks/dhl` (if push is confirmed) |
|---|---|

**Client**
| Method | Path | |
|---|---|---|
| GET, POST, PUT, DELETE | `/api/client/addresses[/{id}]` | delivery addresses |
| GET, DELETE | `/api/client/cart` | read · empty |
| PUT, DELETE | `/api/client/cart/items/{productId}` | set quantity · remove |
| POST | `/api/client/cart/merge` | the visitor's browser cart, at sign-in *(3.11, D-66)* |
| POST | `/api/client/checkout/quote` | D-4 step 1 |
| POST | `/api/client/checkout` | D-4 step 2 → `clientSecret` |
| GET | `/api/client/orders` · `/api/client/orders/{id}` | with shipment tracking |
| POST | `/api/client/orders/{id}/cancel` | while `TO_SHIP` |
| POST | `/api/client/reservations` *(inv #127)* | now returns a `clientSecret` (authorise) |
| GET | `/api/client/reservations` *(inv #37)* · `/api/client/reservations/{id}` | |
| POST | `/api/client/reservations/{id}/cancel` *(inv #128)* | |

**Artisan**
| Method | Path | |
|---|---|---|
| PUT | `/api/artisan/products/{id}` *(inv #119)* | body now includes `sale` and `workshop` |
| GET, PUT | `/api/artisan/products/{id}/availability` | weekly rules + blocked dates |
| GET | `/api/artisan/reservations` *(inv #132)* | |
| POST | `/api/artisan/reservations/{id}/accept` · `/reject` *(inv #134, #135)* · `/cancel` · `/complete` · `/no-show` | |
| GET | `/api/artisan/orders` *(inv #45)* · `/api/artisan/orders/{id}` | |
| POST | `/api/artisan/orders/{id}/ship` | creates the DHL shipment, books the pickup (replaces inv #47's status PATCH) |
| GET | `/api/artisan/orders/{id}/label` | the label PDF |
| POST | `/api/artisan/orders/{id}/cancel` | can't fulfil → full refund |
| GET | `/api/artisan/earnings` · `/api/artisan/payouts` | |
| PUT | `/api/artisan/payout-account` | bank details |

**Guide**: the same booking, earnings and payout endpoints under `/api/guide/…`, plus:
| GET, PUT | `/api/guide/experiences/{id}/availability` · `/api/guide/private-tour` · `/api/guide/private-tour/availability` |
|---|---|

**Admin** (class ADMIN-only. Reads marked † also ADMIN_DATA)
| Method | Path | |
|---|---|---|
| GET | `/api/admin/orders`† · `/api/admin/orders/{id}`† · `/api/admin/payments`† · `/api/admin/shipments`† | |
| POST | `/api/admin/orders/{id}/refund` · `/api/admin/reservations/{id}/refund` | amount chosen, reason required |
| GET | `/api/admin/earnings?status=RELEASED&beneficiary=…` | what is owed |
| POST | `/api/admin/payouts` · `/api/admin/payouts/{id}/mark-paid` · `/mark-failed` | |
| GET | `/api/admin/payouts`† | |

About **40 new endpoints**, on top of the inventory's 135.

---

## Consequences

- **3.3 / 3.4** add the `sale`, `workshop`, `privateTour` and experience price fields from D-1,
  and "a product needs `sale` or `workshop` to be published".
- **3.5** is the largest module: reservations (D-3) and orders (D-5). Order placement needs 3.11
  (cart), 3.12 (payments) and 3.13 (shipping), so the build order is 3.11 → 3.12 → 3.13 →
  then 3.5's order half. Bookings need only 3.12.
- **`SecurityConfig`** gets `/api/webhooks/**` (open, verified by signature).
- **New dependencies**: `stripe-java`, ShedLock (Mongo), an HTTP client for DHL (Spring's
  `RestClient`, no extra library).
- **Plan collection list**: `slot_occupancy`, `checkout_quotes`, `payment_webhook_events`,
  `earnings`, `fx_rates` are added. `payouts` replaces "artisan payouts depend on Q-14".
- **Not decided here, deliberately:** tax / VAT and invoicing obligations of a Hong Kong company
  selling Moroccan goods. That is for an accountant before launch, and it changes invoices, not
  this data model. Domestic carriers cheaper than DHL inside Morocco (Amana…) can come later
  behind `ShippingCarrier`.

---

## Questions for the owner

| ID | Question | Recommendation |
|---|---|---|
| **Q-20** | **Must the artisan accept an order before it is charged**, like a booking? (a) No: the card is charged at checkout, stock is tracked, and the artisan has 5 days to ship or the order is refunded. (b) Yes: authorise at checkout, charge when the artisan accepts (handmade items might not really be in stock). | **(a)**: one payment flow per cart, no 7-day race on orders, and the stock count is the artisan's promise. Revisit for made-to-order items. |
| **Q-21** | **Cancellation and refund policy.** Bookings: when may a client cancel a *confirmed* booking for a refund? Orders: may a client cancel after shipping, or return a delivered item? | **Bookings**: full refund up to **48 h** before the start, none after. A provider cancellation is always a full refund. **Orders**: free cancellation until shipped. After delivery, **no returns at launch**, except damaged or not received, handled by support with an admin refund. |
| **Q-22** | **Who pays the payment costs?** Stripe's card fee (roughly 3–4 % on international cards) and the MAD → HKD conversion fee (about 1–2 %) come out of every sale. With a 5 % commission, the platform could keep close to nothing. (a) The platform absorbs them from its 5 %. (b) They are deducted from the artisan's / guide's share. (c) A service fee is added to the client's total. | Decide with real numbers once the Stripe account is open. Meanwhile **(a)**, and keep the fees recorded on each payment so the decision can be made from data. The code doesn't change much either way. |
| **Q-23** | **Payout rhythm.** Earnings are held **7 days** after delivery or after the session (time for a problem to surface), then paid by bank transfer. How often: on request with a minimum amount, or on fixed dates? | **Twice a month** (1st and 15th), all `RELEASED` earnings, by bank transfer. Simple for the admin, predictable for artisans. |
| *to check* | Confirm with Stripe that the **Hong Kong account can charge in MAD** (D-39). If it can't, prices stay in MAD and the charge is in EUR at the day's rate, which changes D-9 from display-only to "charged". | Check while opening the account, before 3.12 starts. |
