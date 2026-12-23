# Checkout, orders and shipping

Step 3.13 (ADR-002 D-4, D-5, D-6, D-22, D-43, D-44, D-68). Source: `modules/orders/`,
`modules/shipping/`. Shared rules (envelope, errors, roles): [../README.md](../README.md).

The client checks out the whole [cart](../cart/README.md) at once: **one order per artisan**,
each sent as one parcel, all paid together by **one payment charged at once** (no artisan
acceptance, D-43). The artisan ships within `ORDER_SHIP_DAYS` (5 by default); the carrier's
tracking then moves the order. Amounts are in centimes of MAD (ADR-001 D-4).

| Endpoint | Who | What |
|---|---|---|
| `POST /api/client/checkout/quote` | CLIENT | Price the cart for one of my addresses |
| `POST /api/client/checkout` | CLIENT | Turn the quote into orders and a payment (`201`) |
| `GET /api/client/checkout/{checkoutId}` | CLIENT | That checkout again (to pay after a reload) |
| `GET /api/client/orders?status=&page=&limit=` | CLIENT | My orders, newest first |
| `GET /api/client/orders/{id}` | CLIENT | One of them, with its tracking |
| `POST /api/client/orders/{id}/cancel` | CLIENT | Cancel before it ships: everything is refunded |
| `GET /api/artisan/orders?status=&page=&limit=` | ARTISAN | My paid orders (`status=TO_SHIP`: oldest deadline first) |
| `GET /api/artisan/orders/{id}` | ARTISAN | One of them |
| `POST /api/artisan/orders/{id}/ship` | ARTISAN | Book the parcel: tracking number, label, pick-up |
| `GET /api/artisan/orders/{id}/label` | ARTISAN | The label to print (`application/pdf`) |
| `POST /api/artisan/orders/{id}/cancel` | ARTISAN | Cannot send it: the client gets everything back |
| `GET /api/admin/orders?status=&clientId=&artisanId=&checkoutId=&reference=` | `ORDERS_VIEW` | Every order, newest first |
| `GET /api/admin/orders/{id}` | `ORDERS_VIEW` | One order, with its history and refunds |
| `POST /api/admin/orders/{id}/cancel` | `ORDERS_CANCEL` | Cancel before it ships |
| `POST /api/admin/orders/{id}/refund` | `ORDERS_REFUND` | Give money back on a damaged or lost parcel |
| `GET /api/admin/shipments?status=&trackingNumber=` | `ORDERS_VIEW` | Every parcel, newest first |
| `GET /api/admin/shipments/{id}` | `ORDERS_VIEW` | One parcel and its tracking |
| `POST /api/admin/shipments/{id}/refresh` | `SHIPMENTS_MANAGE` | Ask the carrier now |

## 1. Quote

```
POST /api/client/checkout/quote
{ "addressId": "…" }
```

`addressId`: one of the client's addresses ([clients](../clients/README.md)). The cart must be
ready (`readyForCheckout` in the cart view), else `409 CHECKOUT_CART_NOT_READY`.

```json
{
  "quoteId": "…", "expiresAt": "2026-12-23T10:15:00Z",
  "address": { "fullName": "Amina Tazi", "city": "Casablanca", "countryCode": "MA", "…": "…" },
  "groups": [
    {
      "artisan": { "id": "…", "firstName": "Fatima", "lastName": "Zahra", "city": "Safi", "cooperativeName": null },
      "items": [ { "productId": "…", "name": "Tajine", "imageUrl": "https://…", "unitPrice": 35000, "quantity": 2, "lineTotal": 70000 } ],
      "itemsSubtotal": 70000, "shippingFee": 4500, "service": "DOMESTIC", "estimatedDays": 2,
      "international": false, "dutiesPaidByRecipient": false, "problem": null
    }
  ],
  "itemsTotal": 190000, "shippingTotal": 8000, "total": 198000, "currency": "MAD", "shippable": true
}
```

- A quote holds for `CHECKOUT_QUOTE_MINUTES` (15 by default). Nothing is reserved yet.
- **`problem`** on a group: that artisan's part cannot be sent to this address, its fee fields
  are `null`, `quoteId` is `null` and `shippable` is `false`. Show the reason and let the client
  remove those products or pick another address:

  | `problem` | Why |
  |---|---|
  | `NO_PICKUP_ADDRESS` | The artisan has not set where the carrier collects parcels |
  | `NO_EXPORT` | The address is outside Morocco and the artisan does not ship abroad |

- **Abroad** (`international: true`): the client pays duties and taxes to the carrier on
  delivery (`dutiesPaidByRecipient`, DAP). Say so before they pay.
- Shipping is priced on the parcel: the products' weights added up, their boxes stacked; the
  weight charged is the larger of the real one and the volume one (L × W × H / 5000), as DHL does.

## 2. Checkout

```
POST /api/client/checkout
{ "quoteId": "…" }
```

`201`, with the orders and the payment:

```json
{
  "checkoutId": "…", "orders": [ { "…": "an order, below" } ], "total": 198000, "currency": "MAD",
  "paymentDueBy": "2026-12-23T10:30:00Z",
  "payment": { "paymentId": "…", "provider": "stripe", "status": "REQUIRES_PAYMENT", "clientSecret": "pi_…_secret_…" }
}
```

- The stock is **taken now**: two clients can never both buy the last one. The loser gets
  `409 CART_NOT_ENOUGH_STOCK` (`details.productId`, `details.stock`) and nothing is checked out.
- **Pay** with `payment.clientSecret` as for a booking ([payments](../payments/README.md)): Stripe's
  Payment Element, or the fake's `POST /api/public/fake-payments/confirm`. The card is charged at
  once. The client has `CHECKOUT_EXPIRY_MINUTES` (30 by default) before `paymentDueBy`.
- **The same `quoteId` again** answers the same checkout (`201`): a double click or a retry makes
  no second order.
- After a reload, `GET /api/client/checkout/{checkoutId}` gives the same answer; `clientSecret`
  is there only while the payment waits.

| Status | When |
|---|---|
| `404 NOT_FOUND` | No such quote of mine |
| `409 CHECKOUT_QUOTE_EXPIRED` | The quote is too old: ask for a new one |
| `409 CHECKOUT_QUOTE_STALE` | The cart, a price or a product changed since the quote: ask for a new one |
| `409 CART_NOT_ENOUGH_STOCK` | Someone bought it first |
| `503 PAYMENT_UNAVAILABLE` | The payment could not start: nothing was checked out, the stock is back, try again |

**Paid** (the webhook, or the fake's confirm): every order becomes `TO_SHIP`, the artisans are
notified, and the products leave the cart. **Declined**, or **not paid in time** (the job runs
every 5 minutes): the orders are `CANCELLED`, the stock goes back, the cart stays as it was.

## 3. An order

```json
{
  "id": "…", "reference": "MS-O-7K2Q9P", "checkoutId": "…",
  "artisan": { "id": "…", "firstName": "Fatima", "lastName": "Zahra", "city": "Safi", "cooperativeName": null },
  "client": null,
  "items": [ { "productId": "…", "name": "Tajine", "imageUrl": "https://…", "unitPrice": 35000, "quantity": 2, "lineTotal": 70000 } ],
  "itemsSubtotal": 70000, "shippingFee": 4500, "total": 74500, "currency": "MAD", "commissionPercent": null,
  "shippingAddress": { "fullName": "Amina Tazi", "phone": "…", "line1": "…", "city": "Casablanca", "postalCode": "20000", "countryCode": "MA" },
  "shipping": { "carrier": "fake", "service": "DOMESTIC", "estimatedDays": 2, "international": false },
  "status": "SHIPPED", "paymentStatus": "PAID",
  "paymentDueBy": "…", "paidAt": "…", "shipBy": "2026-12-28T10:05:00Z", "shippedAt": "…", "deliveredAt": null,
  "tracking": {
    "carrier": "fake", "service": "DOMESTIC", "trackingNumber": "FAKE-1766484300-D7K2Q9P", "status": "IN_TRANSIT",
    "events": [ { "status": "LABEL_CREATED", "at": "…", "description": "Label created", "location": null } ],
    "pickupDate": null
  },
  "refundedAmount": 0, "cancellationReason": null, "cancelledBy": null, "clientSecret": null,
  "statusHistory": null, "refunds": null, "paymentId": null,
  "createdAt": "…", "updatedAt": "…"
}
```

The items, prices and address are copies made at checkout: a later change to the product or the
address book changes nothing. Who sees what: `client` for the artisan and staff
(`{ "id", "userId", "firstName", "lastName" }`: `id` is the client's profile id, which
`POST /api/artisan/conversations` takes to write to them, [messaging](../messaging/README.md));
`commissionPercent` and `tracking.pickupDate` for the artisan and staff; `clientSecret` for the
client while the order waits for payment; `statusHistory`, `refunds` and `paymentId` for staff.

| `status` | Meaning |
|---|---|
| `AWAITING_PAYMENT` | Checked out, not paid yet (the artisan does not see it) |
| `TO_SHIP` | Paid: the artisan ships before `shipBy` |
| `SHIPPED` | With the carrier |
| `DELIVERED` | Delivered (final). The client may now review the artisan |
| `DELIVERY_FAILED` | The carrier reports a problem; it may still be delivered or come back |
| `RETURNED` | Back with the artisan (final). Support contacts the client |
| `CANCELLED` | Not paid, or cancelled before shipping (final); what was paid is refunded |

`paymentStatus`: `PENDING`, `PAID`, `PARTIALLY_REFUNDED`, `REFUNDED`, `FAILED` (declined) or
`CANCELLED` (never paid). One payment pays every order of a checkout; each order counts its own
refunds (`refundedAmount`).

**Tracking statuses** (`tracking.status`, `events[].status`): `LABEL_CREATED`, `PICKED_UP`,
`IN_TRANSIT`, `OUT_FOR_DELIVERY`, `DELIVERED`, `EXCEPTION`, `RETURNED`. The tracking job asks the
carrier every 2 hours.

## 4. Shipping (the artisan)

```
POST /api/artisan/orders/{id}/ship
{ "parcel": { "weightGrams": 2400, "lengthCm": 40, "widthCm": 30, "heightCm": 20 } }
```

- The body is optional: without `parcel`, the parcel is computed from the products. Give it when
  the box differs. Each field is required inside `parcel`: 1–70000 g, 1–300 cm.
- It books the parcel with the carrier at the artisan's **pick-up address**
  (`PUT /api/artisan/profile`, [artisans](../artisans/README.md)): `409 ORDER_NO_PICKUP_ADDRESS`
  without one. `503 SHIPPING_UNAVAILABLE`: the carrier did not answer, nothing changed.
- Shipping twice answers the same parcel.
- `GET …/label` answers the PDF to print and stick on the parcel. It is kept 90 days.
- Not shipped by `shipBy`: the hourly job cancels the order and refunds the client in full.

**Until DHL** (D-49): the carrier is a fake (`SHIPPING_CARRIER=fake`). Its tracking numbers start
with `FAKE-`; the parcel moves one step every `FAKE_SHIPPING_STEP_MINUTES` (30 by default) and
ends as `FAKE_SHIPPING_RESULT` says (`delivered`, `exception`, or `returned`). Its prices:
Morocco 35 MAD up to 1 kg then 10 MAD per started kg; abroad 250 MAD up to 1 kg then 80 MAD per
started kg. Production refuses to start with it.

## 5. Cancelling and refunds (D-44)

- **Before it ships**, cancelling is free: the client (`reason` optional), the artisan (`reason`
  required, the client reads it) or staff (`ORDERS_CANCEL`) cancel a `TO_SHIP` order; everything
  paid for it is refunded, and the stock goes back. Once `SHIPPED`: `409 ORDER_INVALID_STATUS`.
- **No returns.** A damaged or lost parcel is refunded by staff (`ORDERS_REFUND`):

  ```
  POST /api/admin/orders/{id}/refund
  { "amount": 10000, "reason": "Arrived broken" }
  ```

  Allowed on `SHIPPED`, `DELIVERED`, `DELIVERY_FAILED`, `RETURNED` and `CANCELLED` orders with
  money left. The order does not move. `409 ORDER_NOT_REFUNDABLE`: nothing left;
  `400` on `amount` when it is more than what is left. The client is notified.
- Staff may also cancel with less than everything: `{ "reason": "…", "refundAmount": 5000 }`.
- A refund lowers the artisan's earning: it comes out of the items' price first
  ([payouts](../payouts/README.md)).

## 6. After delivery

- The artisan earns the items' price, less the commission, held `EARNINGS_HOLD_DAYS` after
  delivery ([payouts](../payouts/README.md)).
- The client may review the artisan ([reviews](../reviews/README.md)); the artisan may write to
  the client first once they have paid an order ([messaging](../messaging/README.md)).
- Notifications: see [notifications](../notifications/README.md) (`…_ORDER_…` kinds).
- A client who closes their account: the name, phone and street are removed from their orders
  that are done; an order still on its way keeps them until it is done.

## Staff: shipments

```json
{
  "id": "…", "orderId": "…", "orderReference": "MS-O-7K2Q9P", "carrier": "fake", "service": "DOMESTIC",
  "trackingNumber": "FAKE-…", "status": "IN_TRANSIT", "events": [ "…" ], "international": false,
  "parcel": { "weightGrams": 2000, "lengthCm": 20, "widthCm": 20, "heightCm": 20 },
  "from": { "countryCode": "MA", "city": "Safi", "postalCode": "46000" },
  "to": { "countryCode": "MA", "city": "Casablanca", "postalCode": "20000" },
  "pickupReference": "…", "pickupDate": "2026-12-24", "lastPolledAt": "…", "deliveredAt": null, "createdAt": "…"
}
```

A shipment keeps only the places; the full address is on the order and the label.
