# Statistics

> For: admin-dash (staff). Added 2026-12-25 (P1.0), last changed 2026-12-26 (P1.9).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

One call gives the dashboard all its figures: accounts, what is on the marketplace, bookings, and the data of
the charts. They are counted at each call.

**Screens that need it:** dashboard.

## The flow

1. The dashboard opens → [`GET /api/admin/stats`](#get-apiadminstats) → the cards and charts.

## Endpoints

| Endpoint | What it does |
|---|---|
| [`GET /api/admin/stats`](#get-apiadminstats) | Every figure of the dashboard. |

### `GET /api/admin/stats`

Every figure of the dashboard.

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
| `data.breakdowns.artisanCrafts[].key` | string | no | The value |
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
        { "key": "Tissage", "count": 2 },
        { "key": "Maroquinerie", "count": 1 },
        { "key": "Poterie", "count": 1 }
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

## What the frontend must build

- **Screens:** the cards and the charts.
- **States:** loading, empty, error (with a retry), success.
- **Translation keys** (every language of the app: landing and partner-dash fr, en, ar;
  admin-dash fr, en): the shared error texts of [basics.md](basics.md), and the texts of the
  screens, including one text per role, booking status, product and experience category; languages and countries from their codes. Suggested names: `STATS.ERROR.<CODE>` and `STATS.<KEY>`.
- **Rules to respect:** ask once when the page opens, not in a loop: everything is counted each time.

## What changed for existing screens

2026-12-26 (P1.9): the same four figures no longer count what staff hid. Nothing to change in the app.

2026-12-26 (P1.15): `productsPublished`, `experiencesPublished`, `productCategories` and `experienceCategories`
no longer count the deleted items, nor those of suspended artisans or of guides not shown to visitors. The
figures can go down; the fields are the same. Nothing to change in the app.
