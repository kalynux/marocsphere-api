# Notifications

> For: every app: the landing site (clients), partner-dash (artisans, guides) and admin-dash (staff: only support agents receive some). Added 2026-12-25 (P1.0), last changed 2026-12-29 (P3.4).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

The server tells people what happened to them: a booking to answer, an order shipped, a message, a
review. They read, mark and delete their notifications. There is no push: the app asks for the unread
count from time to time. Among staff, only the support agent who holds a support conversation receives some:
`MESSAGE_RECEIVED`, when the person writes to them again. For other staff the list is empty.

**Screens that need it:** the bell in the header, the notifications page.

## The flow

1. The app shows the bell → it asks for [`GET /api/account/notifications/unread-count`](#get-apiaccountnotificationsunread-count) when it starts and then about every minute → the number on the bell.
2. The person opens the list → [`GET /api/account/notifications`](#get-apiaccountnotifications) → one line per notification, its text built from `kind` and `data`.
3. They open one → [`PATCH /api/account/notifications/{id}/read`](#patch-apiaccountnotificationsidread) → the page it points at.
4. They mark everything read → [`PATCH /api/account/notifications/read-all`](#patch-apiaccountnotificationsread-all) → the bell shows none.
5. They delete one → [`DELETE /api/account/notifications/{id}`](#delete-apiaccountnotificationsid) → it leaves the list.

## Kinds

Write the text from `kind` and `data`, in the language of the app. Use `title` and `message` only for a
`kind` the app does not know: they are in French.

| `kind` | Who gets it | When | `data` |
|---|---|---|---|
| `PROVIDER_BOOKING_TO_ANSWER` | artisan, guide | A booking was paid: accept or refuse it before `confirmBy` | booking data, `confirmBy` |
| `PROVIDER_BOOKING_REMINDER` | artisan, guide | Still not answered: 12 hours before `confirmBy`, or half-way when they had less than 24 hours in all | booking data, `confirmBy` |
| `PROVIDER_BOOKING_EXPIRED` | artisan, guide | They did not answer in time | booking data |
| `PROVIDER_BOOKING_CANCELLED` | artisan, guide | The client or MarocSphere cancelled a paid booking | booking data, `cancelledBy`, `reason`; `refundAmount` and `currency` when it was charged |
| `CLIENT_BOOKING_CONFIRMED` | client | The artisan or guide accepted | booking data |
| `CLIENT_BOOKING_REMINDER` | client | Their session starts in 24 hours; not for a booking confirmed later than that | booking data; `meetingPoint` for an experience |
| `CLIENT_BOOKING_REJECTED` | client | Refused; nothing was charged | booking data, `reason` |
| `CLIENT_BOOKING_EXPIRED` | client | Not answered in time; nothing was charged | booking data |
| `CLIENT_BOOKING_CANCELLED` | client | The artisan, the guide or MarocSphere cancelled | booking data, `cancelledBy`, `reason`; `refundAmount` and `currency` when it was charged |
| `CLIENT_BOOKING_COMPLETED` | client | The session is over: invite them to review `providerType` / `providerId` | booking data |
| `CLIENT_BOOKING_REFUNDED` | client | Money was given back after the booking closed | `reservationId`, `reference`, `amount`, `totalRefunded`, `currency` |
| `PROVIDER_ORDER_TO_SHIP` | artisan | An order was paid: ship it before `shipBy` | `orderId`, `reference`, `status`, `shipBy` |
| `PROVIDER_ORDER_REMINDER` | artisan | Still not shipped: 24 hours before `shipBy`, or half-way when they had less than 48 hours in all | `orderId`, `reference`, `status`, `shipBy` |
| `PROVIDER_ORDER_CANCELLED` | artisan | A paid order was cancelled: do not ship it | `orderId`, `reference`, `status`, `cancelledBy`, `reason` |
| `PROVIDER_ORDER_RETURNED` | artisan | The carrier brought the parcel back | `orderId`, `reference`, `status` |
| `CLIENT_ORDER_PAID` | client | The payment went through | `orderId`, `reference`, `status`, `shipBy` |
| `CLIENT_ORDER_SHIPPED` | client | The artisan shipped it | `orderId`, `reference`, `status`, `trackingNumber`, `carrier` |
| `CLIENT_ORDER_DELIVERED` | client | Delivered: invite them to review the artisan | `orderId`, `reference`, `status` |
| `CLIENT_ORDER_DELIVERY_PROBLEM` | client | The carrier reports a problem (`status` is `DELIVERY_FAILED`) or brought it back (`RETURNED`) | `orderId`, `reference`, `status` |
| `CLIENT_ORDER_CANCELLED` | client | A paid order was cancelled by the artisan, MarocSphere or the shipping deadline; refunded | `orderId`, `reference`, `status`, `cancelledBy`, `reason` |
| `CLIENT_ORDER_REFUNDED` | client | Money was given back on an order (a damaged or lost parcel) | `orderId`, `reference`, `amount`, `totalRefunded`, `currency` |
| `PROVIDER_REVIEW_RECEIVED` | artisan, guide | A client reviewed them for the first time | `reviewId`, `rating` |
| `PROVIDER_PAYOUT_PREPARED` | artisan, guide | A transfer is being prepared: the money is not sent yet | `payoutId`, `reference`, `amount`, `currency` |
| `PROVIDER_PAYOUT_FAILED` | artisan, guide | The transfer did not go through; its amount goes to the next one. They should check their bank account | `payoutId`, `reference`, `amount`, `currency`, `reason` (as staff wrote it) |
| `PROVIDER_PAYOUT_PAID` | artisan, guide | A transfer was sent to them | `payoutId`, `reference`, `amount`, `currency` |
| `PAYOUT_ACCOUNT_CHANGED` | artisan, guide | Their bank account was saved: if it was not them, they must tell support | `first` (no account before), `ribLast4` |
| `MESSAGE_RECEIVED` | anyone in a conversation | A message arrived and they had nothing unread in that conversation | `conversationId`, `conversationType` (`DIRECT` or `SUPPORT`), `messageId`, `senderRole`, `senderName` (absent when support wrote), `preview` |
| `SUPPORT_CONVERSATION_CLOSED` | client, artisan, guide | Support closed their request | `conversationId` |
| `PROVIDER_LISTING_HIDDEN` | artisan, guide | MarocSphere hid one of their products or experiences, or changed the reason | `listingType` (`PRODUCT` or `EXPERIENCE`), `listingId`, `title`, `reason` (as staff wrote it) |
| `PROVIDER_LISTING_SHOWN` | artisan, guide | MarocSphere shows it again: visitors see it if it is published | `listingType`, `listingId`, `title` |
| `REPORT_DECIDED` | client, artisan, guide | MarocSphere looked at something they reported | `outcome` (`ACTION_TAKEN` or `NO_PROBLEM_FOUND`), `itemType` (`PRODUCT`, `EXPERIENCE`, `ARTISAN`, `GUIDE`, `REVIEW`, `MESSAGE` or `POST`), `itemId`; `conversationId` for a message |
| `CLIENT_POST_HIDDEN` | client | One of their posts is hidden | `postId`; `automatic` (`true`: several people reported it, staff are to look at it); `reason` (as staff wrote it, absent when `automatic`) |
| `CLIENT_POST_SHOWN` | client | It is on the site again | `postId` |
| `TRIP_REQUEST_RECEIVED` | client | Someone asks to join the travel group they organise (D-212) | `tripId`, `tripTitle` |
| `TRIP_REQUEST_ACCEPTED`, `TRIP_REQUEST_DECLINED` | client | The organiser answered their request | the same |
| `TRIP_INVITATION` | client | Support proposes a travel group: they accept or refuse | the same |
| `TRIP_MEMBER_REMOVED` | client | They were taken out of the group | the same |
| `TRIP_MESSAGE_RECEIVED` | client | The first message of a group they have not read | the same |
| `TRIP_HIDDEN` | client | MarocSphere hid a group they are in, or changed the reason | the same and `reason` |
| `TRIP_SHOWN` | client | The group is on the site again | `tripId`, `tripTitle` |
| `TRIP_CHANGED` | client | The organiser changed the city or the dates: they say whether they still come | `tripId`, `tripTitle` |
| `TRIP_CLOSED` | client | The organiser closed a group they are in | the same |
| `TRIP_MEMBER_LEFT` | client | Someone left the group they organise | the same |
| `TRIP_ORGANISER_GIVEN` | client | The organiser gave them the group | the same |
| `PROVIDER_DEPARTURE_JOINED`, `PROVIDER_DEPARTURE_LEFT` | guide | Someone joined their departure, or gave their places back (D-213) | `departureId`, `departureTitle`, `startAt`, `meetingPoint`, `people` |
| `PROVIDER_DEPARTURE_APPROVED` | guide | Staff read their first departure: it is on the site | the same without `people` |
| `PROVIDER_DEPARTURE_CONFIRMED` | guide | Enough people joined | the same |
| `PROVIDER_DEPARTURE_CANCELLED` | guide | Cancelled, but not by them | the same, `cause` (`MINIMUM_NOT_REACHED`, `NOT_APPROVED`, `STAFF`) and `reason` (with `STAFF`) |
| `CLIENT_DEPARTURE_CONFIRMED` | client | A departure they joined leaves for sure | `departureId`, `departureTitle`, `startAt`, `meetingPoint` |
| `CLIENT_DEPARTURE_CANCELLED` | client | It is cancelled | the same, `cause` (`MINIMUM_NOT_REACHED`, `HOST`, `STAFF`, `HOST_LEFT`) and `reason` (with `HOST` and `STAFF`) |
| `CLIENT_DEPARTURE_PLACE_FOUND` | client | They waited, and are in (D-214) | the same as confirmed |
| `CLIENT_DEPARTURE_STILL_COMING` | client | It leaves in three days: do they still come? (D-214) | the same as confirmed |
| `CLIENT_DEPARTURE_REMOVED` | client | Support took them out of it | the same as confirmed |

**Booking data** is `reference`, `offeringType`, `offeringId`, `title`, `providerType`, `providerId`,
`startAt`, `timezone` and `participants`. Amounts are in centimes; a `refundAmount` of `0` is a late
cancellation without a refund. `cancelledBy` is `CLIENT`, `ARTISAN`, `GUIDE` or `ADMIN` (MarocSphere), and
`SYSTEM` for an order past its shipping deadline.

**Reminders** (`PROVIDER_BOOKING_REMINDER`, `PROVIDER_ORDER_REMINDER`, `CLIENT_BOOKING_REMINDER`) come once, and
not at all when the booking or the order moved first. The notification does not hold the phone number to call: it
is on the page of the booking, when the artisan or guide gave one.

**Which ones are also emails.** Every kind of this table also sends an email in the person's language, except
`CLIENT_BOOKING_COMPLETED`, `REPORT_DECIDED`, `CLIENT_POST_HIDDEN` and `CLIENT_POST_SHOWN`. A payment for several orders gives one `CLIENT_ORDER_PAID` per order and one
email with all of them. A message gives its email only if it is still unread 10 minutes later. The emails of
`PROVIDER_REVIEW_RECEIVED`, `MESSAGE_RECEIVED` and `SUPPORT_CONVERSATION_CLOSED` can be switched off:
[email-preferences.md](email-preferences.md). The notification comes in every case.
Two emails have no notification. A client who cancels a booking or an order themselves gets one when money
comes back to them, with the amount. A client is invited to review an artisan or a guide one day after the
session was completed or the order delivered: once for each artisan or guide, and not when they reviewed them
already. Its button opens the booking or the order; the `reviews` switch stops it.

## What it opens

| `refType` | `refId` is | Opens |
|---|---|---|
| `RESERVATION` | the booking | the booking |
| `ORDER` | the order | the order |
| `REVIEW` | the review | the reviews received; with the kind `REPORT_DECIDED`, nothing |
| `CONVERSATION` | the conversation | the conversation; `data.conversationType` says whether it is a direct one or the support chat |
| `PAYOUT` | the payout | the payout |
| `PAYOUT_ACCOUNT` | the bank account | the bank account page |
| `PRODUCT` | the product | the product; it may have been deleted since |
| `EXPERIENCE` | the experience | the experience; it may have been deleted since |
| `POST` | the post | the client's own posts; with the kind `REPORT_DECIDED`, nothing |
| `ARTISAN`, `GUIDE`, `MESSAGE` | what they reported | nothing |

**`REPORT_DECIDED` opens nothing**, whatever its `refType`: the item may have been hidden, and it is not the person's own.

## A notification

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | Its id |
| `kind` | string | no | What happened ([kinds](#kinds)). One of `PROVIDER_BOOKING_TO_ANSWER`, `CLIENT_BOOKING_CONFIRMED`, `CLIENT_BOOKING_REJECTED`, `CLIENT_BOOKING_EXPIRED`, `PROVIDER_BOOKING_EXPIRED`, `CLIENT_BOOKING_CANCELLED`, `PROVIDER_BOOKING_CANCELLED`, `CLIENT_BOOKING_COMPLETED`, `CLIENT_BOOKING_REFUNDED`, `PROVIDER_PAYOUT_PAID`, `PAYOUT_ACCOUNT_CHANGED`, `PROVIDER_ORDER_TO_SHIP`, `CLIENT_ORDER_PAID`, `CLIENT_ORDER_SHIPPED`, `CLIENT_ORDER_DELIVERED`, `CLIENT_ORDER_DELIVERY_PROBLEM`, `CLIENT_ORDER_CANCELLED`, `PROVIDER_ORDER_CANCELLED`, `PROVIDER_ORDER_RETURNED`, `CLIENT_ORDER_REFUNDED`, `PROVIDER_REVIEW_RECEIVED`, `MESSAGE_RECEIVED`, `SUPPORT_CONVERSATION_CLOSED`, `PROVIDER_LISTING_HIDDEN`, `PROVIDER_LISTING_SHOWN`, `PROVIDER_BOOKING_REMINDER`, `PROVIDER_ORDER_REMINDER`, `CLIENT_BOOKING_REMINDER`, `PROVIDER_PAYOUT_PREPARED`, `PROVIDER_PAYOUT_FAILED`, `REPORT_DECIDED`, `CLIENT_POST_HIDDEN`, `CLIENT_POST_SHOWN`, `TRIP_REQUEST_RECEIVED`, `TRIP_REQUEST_ACCEPTED`, `TRIP_REQUEST_DECLINED`, `TRIP_INVITATION`, `TRIP_MEMBER_REMOVED`, `TRIP_MESSAGE_RECEIVED`, `TRIP_HIDDEN`, `TRIP_SHOWN` |
| `category` | string | no | The group it belongs to, for tabs or icons. One of `RESERVATION`, `REVIEW`, `ORDER`, `PAYMENT`, `MESSAGE`, `FAVORITE`, `SYSTEM` |
| `title` | string | no | A French text, only for a `kind` the app does not know |
| `message` | string | no | A French text, only for a `kind` the app does not know |
| `data` | object | no | What the text needs; it depends on `kind` |
| `refType` | string | yes | What it opens ([what it opens](#what-it-opens)) |
| `refId` | string | yes | The id of what it opens |
| `read` | boolean | no | Whether it was read |
| `readAt` | string (UTC time) | yes | When it was read |
| `createdAt` | string (UTC time) | no | When it was created |

```json
{
  "id": "6b2e446b30a1b2a0d4b9fe4b",
  "kind": "MESSAGE_RECEIVED",
  "category": "MESSAGE",
  "title": "Nouveau message",
  "message": "Hassan Idrissi : Oui, bien sûr.",
  "data": {
    "conversationId": "5eed000e0000000000000001",
    "conversationType": "DIRECT",
    "messageId": "6b2e446b30a1b2a0d4b9fe4a",
    "senderRole": "GUIDE",
    "senderName": "Hassan Idrissi",
    "preview": "Oui, bien sûr."
  },
  "refType": "CONVERSATION",
  "refId": "5eed000e0000000000000001",
  "read": false,
  "readAt": null,
  "createdAt": "2026-12-25T10:24:43.229Z"
}
```

## Endpoints

| Endpoint | What it does |
|---|---|
| [`GET /api/account/notifications`](#get-apiaccountnotifications) | My notifications, newest first. |
| [`GET /api/account/notifications/unread-count`](#get-apiaccountnotificationsunread-count) | How many I have not read. |
| [`PATCH /api/account/notifications/{id}/read`](#patch-apiaccountnotificationsidread) | Marks one read. |
| [`PATCH /api/account/notifications/read-all`](#patch-apiaccountnotificationsread-all) | Marks all of mine read. |
| [`DELETE /api/account/notifications/{id}`](#delete-apiaccountnotificationsid) | Deletes one. |

### `GET /api/account/notifications`

My notifications, newest first.

| | |
|---|---|
| Who may call it | Anyone signed in |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Query parameters**

| Name | Type | Required | Default | Allowed values / limits | Meaning |
|---|---|---|---|---|---|
| `unread` | boolean | no | `false` | `true`, `false` | Only the unread ones |
| `page` | integer | no | 1 | ≥ 1 | Page number |
| `limit` | integer | no | 20 | 1 to 100 | Entries per page |

**Example request**

```http
GET /api/account/notifications?unread=true&limit=1 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[]` | object | no | One entry of the list: [a notification](#a-notification) |
| `meta` | object | no | Paging: `total`, `page`, `limit`, `pages` ([basics.md](basics.md)) |

```json
{
  "success": true,
  "data": [
    {
      "id": "6b2e446b30a1b2a0d4b9fe4b",
      "kind": "MESSAGE_RECEIVED",
      "category": "MESSAGE",
      "title": "Nouveau message",
      "message": "Hassan Idrissi : Oui, bien sûr.",
      "data": {
        "conversationId": "5eed000e0000000000000001",
        "conversationType": "DIRECT",
        "messageId": "6b2e446b30a1b2a0d4b9fe4a",
        "senderRole": "GUIDE",
        "senderName": "Hassan Idrissi",
        "preview": "Oui, bien sûr."
      },
      "refType": "CONVERSATION",
      "refId": "5eed000e0000000000000001",
      "read": false,
      "readAt": null,
      "createdAt": "2026-12-25T10:24:43.229Z"
    }
  ],
  "meta": { "total": 8, "page": 1, "limit": 1, "pages": 8 }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | `page` is below 1, or `limit` is not 1 to 100 | A bug in the app: show a generic error |
| 400 | `REQUEST_MALFORMED` | A query parameter has the wrong type or an unknown value | A generic error: it is a bug in the app |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |

**Paging and sorting:** paged with `page` and `limit`; newest first.

### `GET /api/account/notifications/unread-count`

How many I have not read. Cheap enough to ask often.

| | |
|---|---|
| Who may call it | Anyone signed in |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Example request**

```http
GET /api/account/notifications/unread-count HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data.count` | integer | no | Number of unread notifications |

```json
{ "success": true, "data": { "count": 8 } }
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |

**Paging and sorting:** not a list.

### `PATCH /api/account/notifications/{id}/read`

Marks one read.

| | |
|---|---|
| Who may call it | Anyone signed in |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None; a second call changes nothing |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The notification |

**Body:** none.

**Example request**

```http
PATCH /api/account/notifications/6b2e446b30a1b2a0d4b9fe4b/read HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a notification](#a-notification) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446b30a1b2a0d4b9fe4b",
    "kind": "MESSAGE_RECEIVED",
    "category": "MESSAGE",
    "title": "Nouveau message",
    "message": "Hassan Idrissi : Oui, bien sûr.",
    "data": {
      "conversationId": "5eed000e0000000000000001",
      "conversationType": "DIRECT",
      "messageId": "6b2e446b30a1b2a0d4b9fe4a",
      "senderRole": "GUIDE",
      "senderName": "Hassan Idrissi",
      "preview": "Oui, bien sûr."
    },
    "refType": "CONVERSATION",
    "refId": "5eed000e0000000000000001",
    "read": true,
    "readAt": "2026-12-25T10:24:43.758Z",
    "createdAt": "2026-12-25T10:24:43.229Z"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 404 | `NOT_FOUND` | No such notification of mine | Remove it from the list |

**Paging and sorting:** not a list.

### `PATCH /api/account/notifications/read-all`

Marks all of mine read.

| | |
|---|---|
| Who may call it | Anyone signed in |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Body:** none.

**Example request**

```http
PATCH /api/account/notifications/read-all HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data.updated` | integer | no | How many were marked read |

```json
{ "success": true, "data": { "updated": 7 } }
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |

**Paging and sorting:** not a list.

### `DELETE /api/account/notifications/{id}`

Deletes one.

| | |
|---|---|
| Who may call it | Anyone signed in |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The notification |

**Example request**

```http
DELETE /api/account/notifications/6b2e446b30a1b2a0d4b9fe4b HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | null | yes | Always `null` |
| `message` | string | no | `"Notification deleted"`: a note for developers, not for the screen |

```json
{ "success": true, "data": null, "message": "Notification deleted" }
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 404 | `NOT_FOUND` | No such notification of mine | Remove it from the list |

**Paging and sorting:** not a list.

## What the frontend must build

- **Screens:** the bell with its count; the list with an "unread only" filter.
- **States:** loading, empty, error (with a retry), success; no notification yet.
- **Translation keys** (every language of the app: landing and partner-dash fr, en, ar;
  admin-dash fr, en): the shared error texts of [basics.md](basics.md), and the texts of the
  screens, including one text per `kind` this app's people receive. Suggested names: `NOTIFICATION.ERROR.<CODE>` and `NOTIFICATION.<KEY>`.
- **Rules to respect:** show times of `data` in `data.timezone`; stop asking for the count after a `401`; an unknown `kind` shows `title` and `message` instead of failing.

## What changed for existing screens

- **2026-12-30 (P6.1):** two new kinds to translate on the landing site, `CLIENT_POST_HIDDEN` (one text when `automatic`, another with the
  `reason`) and `CLIENT_POST_SHOWN`; both open "my posts". `refType` and the `itemType` of `REPORT_DECIDED` can be `POST`. No email. partner-dash and admin-dash: nothing.
- **2026-12-29 (P3.4):** a new kind to translate on the landing site and in partner-dash, `REPORT_DECIDED`, one text per
  `outcome`; it opens nothing. `refType` can also be `ARTISAN`, `GUIDE` or `MESSAGE`. admin-dash: nothing.
- **2026-12-28 (P2.6):** five new kinds to translate: `CLIENT_BOOKING_REMINDER` on the landing site;
  `PROVIDER_BOOKING_REMINDER`, `PROVIDER_ORDER_REMINDER`, `PROVIDER_PAYOUT_PREPARED` and `PROVIDER_PAYOUT_FAILED` in
  partner-dash. Until then the app shows their French `title` and `message`. admin-dash: nothing.

Since P1.2 (2026-12-26), the same events also send emails: no answer changes. Their buttons open pages of the apps:
on the landing site `/account/bookings/{id}`, `/account/orders`, `/account/orders/{id}`,
`/account/messages?conversation={id}` and `/account/support`; in partner-dash `/reservations/{id}`, `/orders/{id}`,
`/payouts/{id}`, `/payout-account`, `/reviews`, `/messages?conversation={id}`, `/support`, `/products/{id}` and
`/experiences/{id}`; in admin-dash `/inbox?conversation={id}`. Keep these addresses working, and send a person who
is not signed in to the sign-in and then back to the page.

Since P1.9 (2026-12-26), there are two more kinds, `PROVIDER_LISTING_HIDDEN` and `PROVIDER_LISTING_SHOWN`, sent to
artisans and guides, and `refType` can also be `PRODUCT` or `EXPERIENCE`. partner-dash needs their text and where they
open; the other apps have nothing to change.

Added 2026-12-30 (D-212): the eight `TRIP_…` kinds, on the landing site only; each opens the group `data.tripId`. `refType` can be
`TRIP`, and the `itemType` of `REPORT_DECIDED` `TRIP` or `TRIP_MESSAGE`.

Added 2026-12-30 (D-213): four more `TRIP_…` kinds; `CLIENT_DEPARTURE_…` opens the departure `data.departureId` on the landing site,
`PROVIDER_DEPARTURE_…` on partner-dash. `refType` can be `DEPARTURE`.
