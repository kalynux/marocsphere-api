# Statistics

> For: admin-dash (staff). Added 2026-12-25 (P1.0), last changed 2026-12-29 (P4.3).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

One call gives the dashboard all its figures: accounts, what is on the marketplace, bookings, and the data of
the charts. A second call gives the money of a period: what clients were charged and refunded, the commission, the payment
fees, what is left, and who sold most. Both are counted at each call.

**Screens that need it:** dashboard.

## The flow

1. The dashboard opens → [`GET /api/admin/stats`](#get-apiadminstats) → the cards and charts.
2. In the same page → [`GET /api/admin/stats/money`](#get-apiadminstatsmoney) without dates → the money tiles, the month chart and
   its table, the best sellers. The person chooses another period → the same call with `from` and `to`.

## Endpoints

| Endpoint | What it does |
|---|---|
| [`GET /api/admin/stats`](#get-apiadminstats) | Every figure of the dashboard but the money. |
| [`GET /api/admin/stats/money`](#get-apiadminstatsmoney) | The money of a period, in total and per month. |
| [`GET /api/admin/stats/todo`](#get-apiadminstatstodo) | What waits for the member who asks, and the next departures. |

### `GET /api/admin/stats/todo`

What waits for the member who asks (D-217). Every staff member may call it; a line is there only when they hold the permission to
deal with it and something waits.

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data.generatedAt` | string (UTC time) | no | Now |
| `data.items[]` | array | no | `kind` and `count` (above 0), the most urgent first. Empty: nothing waits |
| `data.nextDepartures[]` | array | yes | The six next ones: `id`, `title`, `city`, `startDate`, `startTime`, `status` (`OPEN`, `CONFIRMED`), `decideBy`, `peopleCount`, `minPeople`, `maxPeople`, `sold` (its agency agreed), `paused`, `hostOnSite` (false: its guide or cooperative has no public page, so no traveller finds it). `null` without `COMMUNITY_VIEW` |

| `kind` | Permission | What waits |
|---|---|---|
| `REPORT` | `REPORTS_HANDLE` | Open report cases |
| `PARTNER_REPORT` | `COOPERATIVES_EDIT` | What partners told about a departure |
| `ORDER_LATE` | `ORDERS_VIEW` | Orders whose day to ship is over |
| `DELIVERY_FAILED` | `SHIPMENTS_MANAGE` | Parcels the carrier could not deliver |
| `DEPARTURE_TO_READ` | `COMMUNITY_MODERATE` | A guide's first departure |
| `DEPARTURE_SHORT` | `COMMUNITY_VIEW` | Too few people, and a week or less to find them |
| `DEPARTURE_WITHOUT_AGENCY` | `COOPERATIVES_EDIT` | No licensed agency agreed to sell it |
| `GUIDE_TO_CERTIFY` | `GUIDES_CERTIFY` | Guides whose card has to be read |
| `APPLICATION` | `COOPERATIVES_EDIT` | Those who ask to become a partner |
| `LICENCE_TO_CHECK` | `COOPERATIVES_EDIT` | Agencies whose licence nobody saw |
| `ANIMATOR_TO_TRAIN` | `COOPERATIVES_EDIT` | Animators without their training |
| `PARTNER_WITHOUT_LINK` | `COOPERATIVES_EDIT` | Partners who have no private link yet |
| `PAYOUT` | `PAYOUTS_MANAGE` | Payouts to make |

### `GET /api/admin/stats`

Every figure of the dashboard but the money.

| | |
|---|---|
| Who may call it | Staff with the permission `STATS_VIEW` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Example request**

```http
GET /api/admin/stats HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data.generatedAt` | string (UTC time) | no | When it was counted: now |
| `data.accounts[]` | array of objects | no | One entry per role, zeros included (no `DEVELOPER`) |
| `data.accounts[].role` | string | no | `CLIENT`, `ARTISAN`, `GUIDE`, `DMC`, `SUPPORT`, `ADMIN`, `ADMIN_DATA` or `SUPER_ADMIN` |
| `data.accounts[].total` | integer | no | Accounts not closed |
| `data.accounts[].enabled` | integer | no | Of them, enabled |
| `data.accounts[].suspended` | integer | no | Of them, suspended |
| `data.accounts[].newLast30Days` | integer | no | Of them, created in the last 30 days |
| `data.marketplace` | object | no | The size of the marketplace now |
| `data.marketplace.artisansListed` | integer | no | Artisans |
| `data.marketplace.guidesCertified` | integer | no | Certified guides |
| `data.marketplace.guidesListed` | integer | no | Guides shown to visitors |
| `data.marketplace.productsPublished` | integer | no | Products visitors see on the marketplace: published, not deleted, not hidden by staff, of an artisan whose account is enabled |
| `data.marketplace.experiencesPublished` | integer | no | Experiences visitors see on the marketplace: published, not deleted, not hidden by staff, of a guide shown to visitors |
| `data.marketplace.landmarks` | integer | no | Landmarks |
| `data.marketplace.cooperatives` | integer | no | Cooperatives |
| `data.bookings` | object | no | The bookings |
| `data.bookings.total` | integer | no | All bookings |
| `data.bookings.byStatus` | object | no | Number per status, `0` included |
| `data.breakdowns` | object | no | For the charts: at most 10 entries each, largest first; the keys are codes or texts to show translated |
| `data.breakdowns.guideLanguages[]` | array of objects | no | Languages of the guides |
| `data.breakdowns.guideLanguages[].key` | string | no | The value |
| `data.breakdowns.guideLanguages[].count` | integer | no | How many |
| `data.breakdowns.artisanCrafts[]` | array of objects | no | Crafts of the artisans |
| `data.breakdowns.artisanCrafts[].key` | string | no | The craft: a code of [the crafts](artisan-accounts.md#the-crafts) |
| `data.breakdowns.artisanCrafts[].count` | integer | no | How many |
| `data.breakdowns.clientNationalities[]` | array of objects | no | Nationalities of the clients |
| `data.breakdowns.clientNationalities[].key` | string | no | The value |
| `data.breakdowns.clientNationalities[].count` | integer | no | How many |
| `data.breakdowns.productCategories[]` | array of objects | no | Categories of the products counted in `productsPublished`; one without a category is left out |
| `data.breakdowns.productCategories[].key` | string | no | The value |
| `data.breakdowns.productCategories[].count` | integer | no | How many |
| `data.breakdowns.experienceCategories[]` | array of objects | no | Categories of the experiences counted in `experiencesPublished`; one without a category is left out |
| `data.breakdowns.experienceCategories[].key` | string | no | The value |
| `data.breakdowns.experienceCategories[].count` | integer | no | How many |

```json
{
  "success": true,
  "data": {
    "generatedAt": "2026-12-25T10:25:27.245Z",
    "accounts": [
      { "role": "CLIENT", "total": 3, "enabled": 3, "suspended": 0, "newLast30Days": 3 },
      { "role": "ARTISAN", "total": 4, "enabled": 4, "suspended": 0, "newLast30Days": 4 },
      { "role": "GUIDE", "total": 3, "enabled": 3, "suspended": 0, "newLast30Days": 3 },
      { "role": "DMC", "total": 1, "enabled": 1, "suspended": 0, "newLast30Days": 1 },
      { "role": "SUPPORT", "total": 1, "enabled": 1, "suspended": 0, "newLast30Days": 1 },
      { "role": "ADMIN", "total": 1, "enabled": 1, "suspended": 0, "newLast30Days": 1 },
      { "role": "ADMIN_DATA", "total": 1, "enabled": 1, "suspended": 0, "newLast30Days": 1 },
      { "role": "SUPER_ADMIN", "total": 1, "enabled": 1, "suspended": 0, "newLast30Days": 1 }
    ],
    "marketplace": {
      "artisansListed": 4,
      "guidesCertified": 3,
      "guidesListed": 2,
      "productsPublished": 6,
      "experiencesPublished": 4,
      "landmarks": 11,
      "cooperatives": 4
    },
    "bookings": {
      "total": 7,
      "byStatus": {
        "PENDING_PAYMENT": 0,
        "AWAITING_CONFIRMATION": 0,
        "CONFIRMED": 1,
        "COMPLETED": 1,
        "NO_SHOW": 1,
        "REJECTED": 1,
        "EXPIRED": 0,
        "CANCELLED": 3
      }
    },
    "breakdowns": {
      "guideLanguages": [
        { "key": "ar", "count": 3 },
        { "key": "fr", "count": 3 },
        { "key": "en", "count": 2 },
        { "key": "es", "count": 1 }
      ],
      "artisanCrafts": [
        { "key": "WEAVING", "count": 2 },
        { "key": "LEATHERWORK", "count": 1 },
        { "key": "POTTERY", "count": 1 }
      ],
      "clientNationalities": [{ "key": "FR", "count": 2 }, { "key": "GB", "count": 1 }],
      "productCategories": [
        { "key": "POTTERY_CERAMICS", "count": 3 },
        { "key": "LEATHERWORK", "count": 2 },
        { "key": "CARPETS_RUGS", "count": 1 }
      ],
      "experienceCategories": [
        { "key": "CULTURAL", "count": 2 },
        { "key": "CULINARY", "count": 1 },
        { "key": "HISTORICAL", "count": 1 }
      ]
    }
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |

**Paging and sorting:** not a list.

### `GET /api/admin/stats/money`

The money of a period: in total, month by month, and who sold most. Every amount is an integer in **centimes of a
dirham** (`468000` is 4,680.00 MAD).

| | |
|---|---|
| Who may call it | Staff with the permission `STATS_VIEW` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**When an amount counts.** Each one counts on the day it moved, in Moroccan time. One sale may be spread over several
months: charged in December, its commission in January when the session is done, a refund in February.

| Amount | Its day |
|---|---|
| `charged`, `shipping`, `fees`, `payments`, `paymentsWithoutFee` | The client was charged (`capturedAt` of the payment) |
| `refunded` | The refund was made |
| `commission` | The booking was closed or the order delivered |
| `paidOut` | The payout was marked paid |

A past month can still change a little: a refund made **before** the artisan's or guide's money is in a payout lowers the
commission of the month it was earned in. A later refund counts in its own month, as a negative commission.

**Query parameters**

| Name | Type | Required | Default | Allowed values / limits | Meaning |
|---|---|---|---|---|---|
| `from` | string (date `YYYY-MM-DD`) | no | the first day of the month, 11 months before the month of `to` | year 2000 to 2100 | First day, included |
| `to` | string (date `YYYY-MM-DD`) | no | today | year 2000 to 2100; not before `from`; the period touches at most 36 months | Last day, included |

**Example request**

```http
GET /api/admin/stats/money?from=2026-10-01&to=2026-12-28 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data.generatedAt` | string (UTC time) | no | When it was counted: now |
| `data.from`, `data.to` | string (date) | no | The period used, both days included |
| `data.timezone` | string | no | Always `Africa/Casablanca`: where the days and months are cut |
| `data.currency` | string | no | Always `MAD` |
| `data.totals` | object | no | The [figures](#the-figures) of the whole period: the sum of its months |
| `data.months[]` | array of objects | no | One entry per month, oldest first, months with nothing included |
| `data.months[].month` | string (`YYYY-MM`) | no | The month. The first and the last hold only their days of the period |
| `data.months[].figures` | object | no | The [figures](#the-figures) of the month |
| `data.owed` | object | no | What artisans and guides are owed **now**, whatever the period |
| `data.owed.held` | integer | no | Earned, held until 7 days after the session or delivery |
| `data.owed.available` | integer | no | For the next payout. Negative when refunds are larger than what is due |
| `data.owed.inPayout` | integer | no | In a payout that is not marked paid yet |
| `data.orders` | object | no | The orders placed in the period |
| `data.orders.total` | integer | no | How many |
| `data.orders.byStatus` | object | no | Number per status **now**, `0` included: `AWAITING_PAYMENT`, `TO_SHIP`, `SHIPPED`, `DELIVERED`, `DELIVERY_FAILED`, `RETURNED`, `CANCELLED` |
| `data.bookings` | object | no | The bookings made in the period |
| `data.bookings.total` | integer | no | How many |
| `data.bookings.byStatus` | object | no | Number per status **now**, `0` included: `PENDING_PAYMENT`, `AWAITING_CONFIRMATION`, `CONFIRMED`, `COMPLETED`, `NO_SHOW`, `REJECTED`, `EXPIRED`, `CANCELLED` |
| `data.topArtisans[]` | array of objects | no | The artisans who sold most in the period, at most 10, the first sold most; empty when nobody sold |
| `data.topArtisans[].id` | string | no | The artisan's profile id |
| `data.topArtisans[].name` | string | yes | Their name; `null` once the account is closed |
| `data.topArtisans[].count` | integer | no | Sales closed in the period (as in `commission`), those refunded in full left out |
| `data.topArtisans[].sales` | integer | no | What clients paid for them, less the refunds, without shipping |
| `data.topArtisans[].commission` | integer | no | MarocSphere's share of it |
| `data.topGuides[]` | array of objects | no | The same for the guides, with the same fields |

#### The figures

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `payments` | integer | no | Payments charged. One checkout is one payment, even with several orders |
| `charged` | integer | no | What clients were charged, shipping included |
| `shipping` | integer | no | The part of `charged` paid for shipping, before refunds. It is for the carrier, so it is not in `net` |
| `refunded` | integer | no | What clients were given back |
| `commission` | integer | no | MarocSphere's share of the sales closed: sessions done, clients who did not come or cancelled too late to be refunded, orders delivered. Negative when later refunds are larger |
| `fees` | integer | no | What the payment service (Stripe) kept, in dirhams |
| `paymentsWithoutFee` | integer | no | Payments whose fee is not known: they are not in `fees` |
| `net` | integer | no | `commission` less `fees`: what MarocSphere keeps. **Can be negative** |
| `paidOut` | integer | no | What was paid to artisans and guides |

```json
{
  "success": true,
  "data": {
    "generatedAt": "2026-12-28T15:35:38.549Z",
    "from": "2026-10-01",
    "to": "2026-12-28",
    "timezone": "Africa/Casablanca",
    "currency": "MAD",
    "totals": { "payments": 4, "charged": 468000, "shipping": 8000, "refunded": 15000, "commission": 10250, "fees": 2890, "paymentsWithoutFee": 2, "net": 7360, "paidOut": 85500 },
    "months": [
      { "month": "2026-10", "figures": { "payments": 0, "charged": 0, "shipping": 0, "refunded": 0, "commission": 0, "fees": 0, "paymentsWithoutFee": 0, "net": 0, "paidOut": 0 } },
      { "month": "2026-11", "figures": { "payments": 1, "charged": 60000, "shipping": 0, "refunded": 0, "commission": 0, "fees": 1600, "paymentsWithoutFee": 0, "net": -1600, "paidOut": 0 } },
      { "month": "2026-12", "figures": { "payments": 3, "charged": 408000, "shipping": 8000, "refunded": 15000, "commission": 10250, "fees": 1290, "paymentsWithoutFee": 2, "net": 8960, "paidOut": 85500 } }
    ],
    "owed": { "held": 0, "available": 109250, "inPayout": 0 },
    "orders": {
      "total": 2,
      "byStatus": { "AWAITING_PAYMENT": 0, "TO_SHIP": 1, "SHIPPED": 0, "DELIVERED": 1, "DELIVERY_FAILED": 0, "RETURNED": 0, "CANCELLED": 0 }
    },
    "bookings": {
      "total": 3,
      "byStatus": { "PENDING_PAYMENT": 0, "AWAITING_CONFIRMATION": 0, "CONFIRMED": 1, "COMPLETED": 2, "NO_SHOW": 0, "REJECTED": 0, "EXPIRED": 0, "CANCELLED": 0 }
    },
    "topArtisans": [
      { "id": "5eed00030000000000000001", "name": "Fatima Zahra", "count": 1, "sales": 80000, "commission": 4000 },
      { "id": "5eed00030000000000000002", "name": "Youssef Benali", "count": 1, "sales": 70000, "commission": 3500 }
    ],
    "topGuides": [
      { "id": "5eed00040000000000000001", "name": "Hassan Idrissi", "count": 1, "sales": 55000, "commission": 2750 }
    ]
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | The period is wrong. `details.fields.to`: before `from`, more than 36 months, or a year out of 2000 to 2100. `details.fields.from`: a year out of 2000 to 2100 | Show the problem at the date it names; better, do not let such a period be chosen |
| 400 | `REQUEST_MALFORMED` | A date is not a date | A generic error: it is a bug in the app |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |

**Paging and sorting:** not a list.

## What the frontend must build

- **Screens:** the cards and the charts. For the money, on the overview: the choice of the period, the tiles (charged, refunded,
  commission, fees, net, paid out, owed), a chart per month **with the same data as a table**, orders and bookings by status,
  the two lists of best sellers, each linked to the artisan or guide.
- **States:** loading, empty, error (with a retry), success.
- **Translation keys** (every language of the app: landing and partner-dash fr, en, ar;
  admin-dash fr, en): the shared error texts of [basics.md](basics.md), and the texts of the
  screens, including one text per role, booking status, craft, product and experience category; languages and countries from their codes; one text per order status and per money figure. Suggested names: `STATS.ERROR.<CODE>` and `STATS.<KEY>`.
- **Rules to respect:** ask once when the page opens, not in a loop: everything is counted each time. Show the money only to those
  who have `STATS_VIEW`. Say what "net" is where it is shown: the commission less the payment fees. When `paymentsWithoutFee`
  is above 0, say beside `fees` and `net` that the fee of so many payments is not known (always the case on a test site).
  Say that `owed` is the state of now: it does not follow the period.

## What changed for existing screens

2026-12-29 (P4.3): the keys of `artisanCrafts` are codes, no longer the texts artisans typed. To change: show their translation in the chart.

2026-12-28 (P3.3): the new call for the money. `GET /api/admin/stats` is the same.

2026-12-26 (P1.9): the same four figures no longer count what staff hid. Nothing to change in the app.

2026-12-26 (P1.15): `productsPublished`, `experiencesPublished`, `productCategories` and `experienceCategories`
no longer count the deleted items, nor those of suspended artisans or of guides not shown to visitors. The
figures can go down; the fields are the same. Nothing to change in the app.
