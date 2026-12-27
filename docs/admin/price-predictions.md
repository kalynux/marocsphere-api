# Price predictions

> For: admin-dash (staff). Added 2026-12-25 (P1.0), last changed 2026-12-27 (P1.14).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

Charts of predicted prices (meals, hotels, taxis…) per city, month by month. Nothing is stored: each call asks
the prediction service. Until it is connected the figures are made up: `simulated` holds `ASSISTANT`
([basics.md](basics.md)). The owner can also turn them off: `disabled` holds `PRICE_PREDICTIONS`, and the app hides
the page.

**Screens that need it:** price prediction page.

## The flow

1. The page opens → [`GET /api/admin/pricing/cities`](#get-apiadminpricingcities), [`GET /api/admin/pricing/categories`](#get-apiadminpricingcategories), [`GET /api/admin/pricing/tiers`](#get-apiadminpricingtiers) → the choices.
2. A choice is made → [`GET /api/admin/pricing/evolution`](#get-apiadminpricingevolution) → one point per month.

## When the predictions are off

`disabled` holds `PRICE_PREDICTIONS` in `GET /api/public/platform` ([basics.md](basics.md)). Then hide the page and its
menu entry, whatever the member's permissions, and send someone who opens its address to the overview. The four routes
answer `503 PRICING_DISABLED`, the lists of choices included (a member without `PRICING_VIEW` still gets `403`).

Example, `503 PRICING_DISABLED`:

```json
{
  "success": false,
  "requestId": "417ff9af-01ad-4a84-a8a6-67efdc7b61b8",
  "error": {
    "code": "PRICING_DISABLED",
    "message": "Price predictions are turned off",
    "statusCode": 503
  }
}
```

## Endpoints

| Endpoint | What it does |
|---|---|
| [`GET /api/admin/pricing/cities`](#get-apiadminpricingcities) | The cities, as the service names them. |
| [`GET /api/admin/pricing/categories`](#get-apiadminpricingcategories) | The categories and their items. |
| [`GET /api/admin/pricing/tiers`](#get-apiadminpricingtiers) | The levels of comfort. |
| [`GET /api/admin/pricing/evolution`](#get-apiadminpricingevolution) | The predicted price of one item in one city, month by month. |

### `GET /api/admin/pricing/cities`

The cities, as the service names them.

| | |
|---|---|
| Who may call it | Staff with the permission `PRICING_VIEW` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Example request**

```http
GET /api/admin/pricing/cities HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[]` | string | no | A city: send it back unchanged |

```json
{ "success": true, "data": ["Marrakech", "Agadir", "Fès"] }
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |
| 503 | `PRICING_DISABLED` | The owner turned the predictions off ([when they are off](#when-the-predictions-are-off)) | Hide the page, no "Try again" |

**Paging and sorting:** the whole list, not paged (the example is cut).

### `GET /api/admin/pricing/categories`

The categories and their items.

| | |
|---|---|
| Who may call it | Staff with the permission `PRICING_VIEW` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Example request**

```http
GET /api/admin/pricing/categories HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[].name` | string | no | The category: send it back unchanged |
| `data[].items` | string array | no | Its items: send one back unchanged |

```json
{
  "success": true,
  "data": [
    {
      "name": "Restauration",
      "items": ["Meal, Inexpensive Restaurant", "Meal for 2, Mid-range Restaurant, Three-course"]
    },
    { "name": "Hebergement", "items": ["Hotel (3 stars)", "Hotel (5 stars)"] },
    { "name": "Transport", "items": ["Taxi Start", "Taxi 1km"] },
    { "name": "Tourisme & Loisirs", "items": ["Entrance Fee"] },
    { "name": "Shopping", "items": ["Local Crafts"] }
  ]
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |
| 503 | `PRICING_DISABLED` | The owner turned the predictions off ([when they are off](#when-the-predictions-are-off)) | Hide the page, no "Try again" |

**Paging and sorting:** the whole list, not paged.

### `GET /api/admin/pricing/tiers`

The levels of comfort.

| | |
|---|---|
| Who may call it | Staff with the permission `PRICING_VIEW` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Example request**

```http
GET /api/admin/pricing/tiers HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[]` | string | no | `Standard` or `Luxury` |

```json
{ "success": true, "data": ["Standard", "Luxury"] }
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |
| 503 | `PRICING_DISABLED` | The owner turned the predictions off ([when they are off](#when-the-predictions-are-off)) | Hide the page, no "Try again" |

**Paging and sorting:** the whole list, not paged.

### `GET /api/admin/pricing/evolution`

The predicted price of one item in one city, month by month.

| | |
|---|---|
| Who may call it | Staff with the permission `PRICING_VIEW` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Query parameters**

| Name | Type | Required | Default | Allowed values / limits | Meaning |
|---|---|---|---|---|---|
| `city` | string | yes | — | from the list | The city |
| `category` | string | yes | — | from the list | The category |
| `item` | string | yes | — | an item of that category | The item |
| `tier` | string | no | `Standard` | `Standard`, `Luxury` | The level of comfort |
| `from` | string (`yyyy-MM`) | yes | — | — | First month |
| `to` | string (`yyyy-MM`) | yes | — | not before `from`; at most 36 months in all | Last month, included |
| `referencePrice` | integer | no | `12000` | 1 to 100 000 000 (centimes) | The national reference price |

**Example request**

```http
GET /api/admin/pricing/evolution?city=Marrakech&category=Hebergement&item=Hotel%20(3%20stars)&tier=Standard&from=2027-01&to=2027-02&referencePrice=12000 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data.city` | string | no | As asked |
| `data.category` | string | no | As asked |
| `data.item` | string | no | As asked |
| `data.tier` | string | no | As asked |
| `data.referencePrice` | integer | no | The national reference price used, in centimes |
| `data.currency` | string | no | Always `MAD` |
| `data.months[]` | array of objects | no | Every month asked for, in order |
| `data.months[].month` | string | no | `yyyy-MM` |
| `data.months[].price` | integer | yes | Predicted price in centimes; `null` when there is none: leave a gap in the chart |
| `data.months[].confidence` | number | yes | 0 to 1 |
| `data.months[].region` | string | yes | The region the prediction is for |

```json
{
  "success": true,
  "data": {
    "city": "Marrakech",
    "category": "Hebergement",
    "item": "Hotel (3 stars)",
    "tier": "Standard",
    "referencePrice": 12000,
    "currency": "MAD",
    "months": [
      { "month": "2027-01", "price": 8568, "confidence": 0.5, "region": "Fake region" },
      { "month": "2027-02", "price": 8771, "confidence": 0.5, "region": "Fake region" }
    ]
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `REQUEST_MALFORMED` | A query parameter has the wrong type or an unknown value | A generic error: it is a bug in the app |
| 400 | `VALIDATION_ERROR` | A parameter is missing or not in the lists: `details.fields` names it | Show it under the choice |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |
| 503 | `PRICING_UNAVAILABLE` | The prediction service failed or took too long | "Try again in a moment" |
| 503 | `PRICING_DISABLED` | The owner turned the predictions off ([when they are off](#when-the-predictions-are-off)) | Hide the page, no "Try again" |

Example, `400 VALIDATION_ERROR`:

```json
{
  "success": false,
  "requestId": "a6c19371-d4bc-4271-8da5-69a17d2c135b",
  "error": {
    "code": "VALIDATION_ERROR",
    "message": "Validation failed",
    "statusCode": 400,
    "details": { "fields": { "city": "Not one of GET /api/admin/pricing/cities" } }
  }
}
```

**Paging and sorting:** not a list.

## What the frontend must build

- **Screens:** the choices and the chart.
- **States:** loading, empty, error (with a retry), success; asking (it can take several seconds), months without a prediction (a gap); the predictions are off (no page, no menu entry).
- **Translation keys** (every language of the app: landing and partner-dash fr, en, ar;
  admin-dash fr, en): one text per error code of this feature (`PRICING_DISABLED`, `PRICING_UNAVAILABLE`), and the texts of the
  screens. Suggested names: `PRICING.ERROR.<CODE>` and `PRICING.<KEY>`.
- **Rules to respect:** translate the names on the screen, but send them back unchanged; when `simulated` holds `ASSISTANT`, say that the figures are examples.

## What changed for existing screens

The menu shows the page to every member with `PRICING_VIEW` today: read `disabled` first, and hide it when it holds
`PRICE_PREDICTIONS`. Without this change the page shows an error.
