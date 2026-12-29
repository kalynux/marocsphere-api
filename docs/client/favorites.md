# Favorites

> For: the landing site (clients). Added 2026-12-25 (P1.0), last changed 2026-12-29 (P5.2).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

A client keeps products, experiences, artisans and guides, up to 500. A favorite stays when its item
leaves the marketplace, and is then shown as unavailable.

**Screens that need it:** hearts on cards and pages, "my favorites".

## The flow

1. A list of cards opens for a signed-in client → [`GET /api/client/favorites/ids`](#get-apiclientfavoritesids) → the hearts that are full.
2. They press a heart → [`POST /api/client/favorites`](#post-apiclientfavorites) or [`DELETE /api/client/favorites/{itemType}/{itemId}`](#delete-apiclientfavoritesitemtypeitemid) → it fills or empties. Pressing twice is harmless.
3. "My favorites" → [`GET /api/client/favorites`](#get-apiclientfavorites) → the cards.

## The item

`item` is what the marketplace shows for that kind:

| `itemType` | `item` is |
|---|---|
| `PRODUCT` | a product card ([products.md](products.md#a-product-card)) |
| `EXPERIENCE` | an experience card ([experiences.md](experiences.md#an-experience-card)) |
| `ARTISAN` | an artisan ([artisans-and-guides.md](artisans-and-guides.md#an-artisan)) |
| `GUIDE` | a guide ([artisans-and-guides.md](artisans-and-guides.md#a-guide)) |

## A favorite

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | Its id |
| `itemType` | string | no | The kind of item. One of `PRODUCT`, `EXPERIENCE`, `ARTISAN`, `GUIDE` |
| `itemId` | string | no | The item's id |
| `available` | boolean | no | `false` once the item left the marketplace |
| `item` | object | yes | Its card, by `itemType` ([the item](#the-item)); `null` when not `available` |
| `createdAt` | string (UTC time) | no | When it was added |

```json
{
  "id": "6b2e446730a1b2a0d4b9fe21",
  "itemType": "PRODUCT",
  "itemId": "5eed00090000000000000001",
  "available": true,
  "item": {
    "id": "5eed00090000000000000001",
    "name": "Tajine émaillé de Safi",
    "category": "POTTERY_CERAMICS",
    "coverUrl": null,
    "coverSizes": null,
    "sale": { "price": 35000, "currency": "MAD", "stock": 12, "inStock": true },
    "workshop": {
      "pricePerPerson": 45000,
      "currency": "MAD",
      "durationMinutes": 120,
      "maxParticipants": 6,
      "minNoticeHours": 24,
      "description": "Tournez votre propre bol avec Fatima.",
      "city": "Safi"
    },
    "sustainabilityBadge": "GOLD",
    "artisan": {
      "id": "5eed00030000000000000001",
      "firstName": "Fatima",
      "lastName": "Zahra",
      "city": "Safi",
      "cooperativeName": "Coopérative Poterie de Safi",
      "ratingAverage": 0,
      "ratingCount": 0
    },
    "publishedAt": "2026-12-01T11:00:00Z"
  },
  "createdAt": "2026-12-25T10:24:39.172Z"
}
```

## Endpoints

| Endpoint | What it does |
|---|---|
| [`GET /api/client/favorites`](#get-apiclientfavorites) | My favorites with their cards, newest first. |
| [`GET /api/client/favorites/ids`](#get-apiclientfavoritesids) | Every favorite of one kind, as ids, to fill the hearts of a list. |
| [`POST /api/client/favorites`](#post-apiclientfavorites) | Adds a favorite: `201` when added, `200` when it already was one. |
| [`DELETE /api/client/favorites/{itemType}/{itemId}`](#delete-apiclientfavoritesitemtypeitemid) | Removes a favorite. |

### `GET /api/client/favorites`

My favorites with their cards, newest first.

| | |
|---|---|
| Who may call it | A signed-in `CLIENT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Query parameters**

| Name | Type | Required | Default | Allowed values / limits | Meaning |
|---|---|---|---|---|---|
| `itemType` | string (one of) | no | none | `PRODUCT`, `EXPERIENCE`, `ARTISAN`, `GUIDE` | One kind |
| `page` | integer | no | 1 | ≥ 1 | Page number |
| `limit` | integer | no | 20 | 1 to 100 | Entries per page |

**Example request**

```http
GET /api/client/favorites?itemType=PRODUCT HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[]` | object | no | One entry of the list: [a favorite](#a-favorite) |
| `meta` | object | no | Paging: `total`, `page`, `limit`, `pages` ([basics.md](basics.md)) |

```json
{
  "success": true,
  "data": [
    {
      "id": "6b2e446730a1b2a0d4b9fe21",
      "itemType": "PRODUCT",
      "itemId": "5eed00090000000000000001",
      "available": true,
      "item": {
        "id": "5eed00090000000000000001",
        "name": "Tajine émaillé de Safi",
        "category": "POTTERY_CERAMICS",
        "coverUrl": null,
        "coverSizes": null,
        "sale": { "price": 35000, "currency": "MAD", "stock": 12, "inStock": true },
        "workshop": {
          "pricePerPerson": 45000,
          "currency": "MAD",
          "durationMinutes": 120,
          "maxParticipants": 6,
          "minNoticeHours": 24,
          "description": "Tournez votre propre bol avec Fatima.",
          "city": "Safi"
        },
        "sustainabilityBadge": "GOLD",
        "artisan": {
          "id": "5eed00030000000000000001",
          "firstName": "Fatima",
          "lastName": "Zahra",
          "city": "Safi",
          "cooperativeName": "Coopérative Poterie de Safi",
          "ratingAverage": 0,
          "ratingCount": 0
        },
        "publishedAt": "2026-12-01T11:00:00Z"
      },
      "createdAt": "2026-12-25T10:24:39.172Z"
    }
  ],
  "meta": { "total": 1, "page": 1, "limit": 20, "pages": 1 }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | `page` is below 1, or `limit` is not 1 to 100 | A bug in the app: show a generic error |
| 400 | `REQUEST_MALFORMED` | A query parameter has the wrong type or an unknown value | A generic error: it is a bug in the app |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |

**Paging and sorting:** paged with `page` and `limit`; newest first.

### `GET /api/client/favorites/ids`

Every favorite of one kind, as ids, to fill the hearts of a list.

| | |
|---|---|
| Who may call it | A signed-in `CLIENT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Query parameters**

| Name | Type | Required | Default | Allowed values / limits | Meaning |
|---|---|---|---|---|---|
| `itemType` | string (one of) | yes | — | `PRODUCT`, `EXPERIENCE`, `ARTISAN`, `GUIDE` | The kind |

**Example request**

```http
GET /api/client/favorites/ids?itemType=PRODUCT HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data.itemType` | string | no | The kind asked for. One of `PRODUCT`, `EXPERIENCE`, `ARTISAN`, `GUIDE` |
| `data.itemIds` | string array | no | Every item of that kind the client keeps |

```json
{
  "success": true,
  "data": { "itemType": "PRODUCT", "itemIds": ["5eed00090000000000000001"] }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `REQUEST_MALFORMED` | `itemType` is missing or unknown | A generic error: it is a bug in the app |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |

**Paging and sorting:** not paged: every id.

### `POST /api/client/favorites`

Adds a favorite: `201` when added, `200` when it already was one.

| | |
|---|---|
| Who may call it | A signed-in `CLIENT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `itemType` | string | yes | `PRODUCT`, `EXPERIENCE`, `ARTISAN`, `GUIDE` | — | The kind of item |
| `itemId` | string | yes | not blank | — | Its id, as on its page |

**Example request**

```http
POST /api/client/favorites HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{ "itemType": "PRODUCT", "itemId": "5eed00090000000000000001" }
```

**Success: `201 Created`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a favorite](#a-favorite) |
| `message` | string | no | `"Added to favorites"`: a note for developers, not for the screen |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446730a1b2a0d4b9fe21",
    "itemType": "PRODUCT",
    "itemId": "5eed00090000000000000001",
    "available": true,
    "item": {
      "id": "5eed00090000000000000001",
      "name": "Tajine émaillé de Safi",
      "category": "POTTERY_CERAMICS",
      "coverUrl": null,
      "coverSizes": null,
      "sale": { "price": 35000, "currency": "MAD", "stock": 12, "inStock": true },
      "workshop": {
        "pricePerPerson": 45000,
        "currency": "MAD",
        "durationMinutes": 120,
        "maxParticipants": 6,
        "minNoticeHours": 24,
        "description": "Tournez votre propre bol avec Fatima.",
        "city": "Safi"
      },
      "sustainabilityBadge": "GOLD",
      "artisan": {
        "id": "5eed00030000000000000001",
        "firstName": "Fatima",
        "lastName": "Zahra",
        "city": "Safi",
        "cooperativeName": "Coopérative Poterie de Safi",
        "ratingAverage": 0,
        "ratingCount": 0
      },
      "publishedAt": "2026-12-01T11:00:00Z"
    },
    "createdAt": "2026-12-25T10:24:39.172Z"
  },
  "message": "Added to favorites"
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | A field is missing or wrong: `details.fields` names each one | Show each message under its field |
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value has the wrong type | A generic error: it is a bug in the app |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | Nothing on the marketplace has this id | "No longer available" |
| 409 | `FAVORITE_LIMIT_REACHED` | Already 500 favorites | Say so, with a link to the favorites |

**Paging and sorting:** not a list.

### `DELETE /api/client/favorites/{itemType}/{itemId}`

Removes a favorite. It succeeds even when it was not one.

| | |
|---|---|
| Who may call it | A signed-in `CLIENT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `itemType` | string | `PRODUCT`, `EXPERIENCE`, `ARTISAN` or `GUIDE` |
| `itemId` | string (24 hex characters) | The item |

**Example request**

```http
DELETE /api/client/favorites/PRODUCT/5eed00090000000000000001 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | null | yes | Always `null` |
| `message` | string | no | `"Removed from favorites"`: a note for developers, not for the screen |

```json
{ "success": true, "data": null, "message": "Removed from favorites" }
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `REQUEST_MALFORMED` | `itemType` is unknown | A generic error: it is a bug in the app |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |

**Paging and sorting:** not a list.

## What the frontend must build

- **Screens:** the hearts, the page with one tab per kind.
- **States:** loading, empty, error (with a retry), success; no favorite yet, unavailable item (can still be removed).
- **Translation keys** (every language of the app: landing and partner-dash fr, en, ar;
  admin-dash fr, en): one text per error code of this feature (`FAVORITE_LIMIT_REACHED`), and the texts of the
  screens. Suggested names: `FAVORITE.ERROR.<CODE>` and `FAVORITE.<KEY>`.
- **Rules to respect:** a visitor who presses a heart goes to the sign-in and comes back.

## What changed for existing screens

Since P2.8 (2026-12-28), a product or an experience in `item` has no `ratingAverage` and `ratingCount` any more (they were
always `0`): read `artisan.ratingAverage` for a product and `guide.ratingAverage` for an experience, also to sort by rating.
