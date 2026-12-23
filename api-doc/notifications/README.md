# Notifications

Step 3.6; payment kinds 3.12. Source: `modules/notifications/`. Shared rules (envelope, paging, roles):
[../README.md](../README.md).

Every signed-in user has notifications, whatever their role. The API writes them when a booking
moves, a review arrives or a message comes in; the user reads, marks and deletes them.

| Endpoint | Who | What |
|---|---|---|
| `GET /api/account/notifications?unread=&page=&limit=` | signed in | Mine, newest first |
| `GET /api/account/notifications/unread-count` | signed in | `{ "count": 3 }`, for the bell |
| `PATCH /api/account/notifications/{id}/read` | signed in | Mark one read |
| `PATCH /api/account/notifications/read-all` | signed in | Mark all read: `{ "updated": 3 }` |
| `DELETE /api/account/notifications/{id}` | signed in | Delete one |

`unread=true` lists the unread ones only. Someone else's notification answers `404`. There is no
push yet: poll `unread-count` (it is cheap).

---

## A notification

```json
{
  "id": "6b2a85a965b448ced403a32c",
  "kind": "PROVIDER_BOOKING_TO_ANSWER",
  "category": "RESERVATION",
  "title": "Nouvelle réservation à confirmer",
  "message": "Réservation MS-B-4BK5Y6 pour « Private tour with Hassan » du 29/12/2026 à 14:00 (2 pers.). Répondez avant le 24/12/2026 à 14:13, sinon elle expire.",
  "data": {
    "reference": "MS-B-4BK5Y6",
    "offeringType": "GUIDE",
    "offeringId": "5eed00040000000000000001",
    "title": "Private tour with Hassan",
    "providerType": "GUIDE",
    "providerId": "5eed00040000000000000001",
    "startAt": "2026-12-29T14:00:00Z",
    "timezone": "Africa/Casablanca",
    "participants": 2,
    "confirmBy": "2026-12-24T14:13:02.410Z"
  },
  "refType": "RESERVATION",
  "refId": "6b2a85a265b448ced403a32a",
  "read": false,
  "readAt": null,
  "createdAt": "2026-12-22T14:13:02.455Z"
}
```

**Show `kind` + `data`, in the user's language.** `kind` is a stable code; `data` holds what the
text needs. `title` and `message` are a **French fallback** for a kind a frontend does not know
yet. Times in `data` are UTC instants: show them in `data.timezone`, as for bookings.

`refType` / `refId` say what to open: `RESERVATION` (a booking, as the recipient sees it in
[bookings](../bookings/README.md)), `REVIEW` (a [review](../reviews/README.md)) or `CONVERSATION`
(a [conversation](../messaging/README.md): `data.conversationType` says which route opens it),
`PAYOUT` (a payout, `GET /api/{artisan,guide}/payouts/{id}`) or `PAYOUT_ACCOUNT` (the bank
account page): [payouts](../payouts/README.md).

`category` groups kinds for tabs or icons: `RESERVATION`, `ORDER`, `REVIEW`, `MESSAGE` and
`PAYMENT` today; `FAVORITE`, `SYSTEM` come with their modules. `refType` `ORDER` opens the order
(`GET /api/{client,artisan}/orders/{id}`, [orders](../orders/README.md)).

---

## Kinds

| `kind` | Who gets it | When | Extra `data` |
|---|---|---|---|
| `PROVIDER_BOOKING_TO_ANSWER` | artisan or guide | A booking was paid: accept or reject before `confirmBy` | `confirmBy` |
| `CLIENT_BOOKING_CONFIRMED` | client | The provider accepted | |
| `CLIENT_BOOKING_REJECTED` | client | The provider rejected; nothing charged | `reason` |
| `CLIENT_BOOKING_EXPIRED` | client | The provider did not answer in time; nothing charged | |
| `PROVIDER_BOOKING_EXPIRED` | artisan or guide | Same booking, their side | |
| `CLIENT_BOOKING_CANCELLED` | client | The provider or MarocSphere cancelled | `reason`, `cancelledBy`, `refundAmount` + `currency` when it was charged |
| `PROVIDER_BOOKING_CANCELLED` | artisan or guide | The client or MarocSphere cancelled a booking they had seen (paid) | `cancelledBy`, `reason`, `refundAmount` + `currency` when it was charged |
| `CLIENT_BOOKING_COMPLETED` | client | The session is over: invite them to review `providerType` / `providerId` | |
| `CLIENT_BOOKING_REFUNDED` | client | MarocSphere gave money back after the booking closed (3.12); category `PAYMENT` | `reservationId`, `reference`, `amount`, `totalRefunded`, `currency` |
| `PROVIDER_PAYOUT_PAID` | artisan or guide | A transfer was sent to them (3.12); category `PAYMENT` | `payoutId`, `reference`, `amount`, `currency` |
| `PAYOUT_ACCOUNT_CHANGED` | artisan or guide | Their bank account for payouts was saved (3.12): if it was not them, they must tell support; category `PAYMENT` | `first` (no account before), `ribLast4` |
| `PROVIDER_ORDER_TO_SHIP` | artisan | An order was paid (3.13): ship it before `shipBy` | `orderId`, `reference`, `status`, `shipBy` |
| `CLIENT_ORDER_PAID` | client | Their payment for this order went through | `orderId`, `reference`, `status`, `shipBy` |
| `CLIENT_ORDER_SHIPPED` | client | The artisan shipped it | `orderId`, `reference`, `status`, `trackingNumber`, `carrier` |
| `CLIENT_ORDER_DELIVERED` | client | Delivered: invite them to review the artisan | `orderId`, `reference`, `status` |
| `CLIENT_ORDER_DELIVERY_PROBLEM` | client | The carrier reports a problem (`status` `DELIVERY_FAILED`) or brought it back (`RETURNED`) | `orderId`, `reference`, `status` |
| `CLIENT_ORDER_CANCELLED` | client | A paid order was cancelled by the artisan, MarocSphere or the ship-by deadline; refunded | `orderId`, `reference`, `status`, `cancelledBy`, `reason` |
| `PROVIDER_ORDER_CANCELLED` | artisan | A paid order was cancelled by the client, MarocSphere or the deadline: do not ship it | same |
| `PROVIDER_ORDER_RETURNED` | artisan | The carrier brought the parcel back | `orderId`, `reference`, `status` |
| `CLIENT_ORDER_REFUNDED` | client | MarocSphere gave money back on an order without cancelling it (a damaged or lost parcel); category `PAYMENT` | `orderId`, `reference`, `amount`, `totalRefunded`, `currency` |
| `PROVIDER_REVIEW_RECEIVED` | artisan or guide | A client reviewed them for the first time (an edit does not notify) | `reviewId`, `rating` |
| `MESSAGE_RECEIVED` | anyone in a conversation | A message arrived and they had nothing unread in that conversation (the next ones, until they read, add none) | `conversationId`, `conversationType` (`DIRECT` or `SUPPORT`), `messageId`, `senderRole`, `senderName` (absent when support wrote), `preview` |
| `SUPPORT_CONVERSATION_CLOSED` | client, artisan or guide | Support closed their request; write again with a new one | `conversationId` |

The two message kinds and the three payment kinds carry only the extra `data` above. Every booking kind carries `reference`, `offeringType`, `offeringId`, `title`, `providerType`,
`providerId`, `startAt`, `timezone`, `participants`. `cancelledBy` is `CLIENT`, `ARTISAN`, `GUIDE`
or `ADMIN` (MarocSphere). `refundAmount` is in centimes; `0` means a late cancellation with no
refund.

Not notified: an unpaid booking that expires or that the client cancels (the provider never saw
it), and a no-show.

A notification that cannot be written is logged and dropped: it never undoes the booking or the
review. Closing an account deletes its notifications.
