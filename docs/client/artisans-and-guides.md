# Artisans and guides

> For: the landing site (visitors and clients). Added 2026-12-25 (P1.0), last changed 2026-12-26 (P1.10).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

Visitors browse the artisans and the guides, open their pages and read what clients say about them.
Enabled artisans are listed; guides are listed while they are certified and available. Both lists show
the best rated first. Contact details are never shown.

**Screens that need it:** artisan list and page, guide list and page.

## The flow

1. The visitor opens a list → [`GET /api/public/artisans`](#get-apipublicartisans) or [`GET /api/public/guides`](#get-apipublicguides).
2. They open a page → [`GET /api/public/artisans/{id}`](#get-apipublicartisansid) or [`GET /api/public/guides/{id}`](#get-apipublicguidesid); a `404` is a real "not found" page.
3. The page shows the reviews → [`GET /api/public/artisans/{id}/reviews`](#get-apipublicartisansidreviews) or [`GET /api/public/guides/{id}/reviews`](#get-apipublicguidesidreviews).
4. An artisan's pieces are in [products.md](products.md), a guide's experiences in [experiences.md](experiences.md); a guide's private tour is booked by the hour ([bookings.md](bookings.md)).

## An artisan

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | The artisan's id |
| `firstName` | string | no | First name |
| `lastName` | string | no | Last name |
| `craftCategory` | string | no | The craft |
| `bio` | string | yes | Presentation |
| `city` | string | yes | City |
| `cooperative` | object | yes | The cooperative; `null` when independent |
| `cooperative.id` | string | no | Its id |
| `cooperative.name` | string | no | Name |
| `cooperative.city` | string | yes | City |
| `exportEligible` | boolean | no | Whether they ship abroad |
| `ratingAverage` | number | no | Average of the visible reviews, one decimal; `0` when there is none |
| `ratingCount` | integer | no | Number of visible reviews |

```json
{
  "id": "5eed00030000000000000001",
  "firstName": "Fatima",
  "lastName": "Zahra",
  "craftCategory": "Poterie",
  "bio": "Potière depuis vingt ans, émaux traditionnels de Safi.",
  "city": "Safi",
  "cooperative": { "id": "5eed00070000000000000001", "name": "Coopérative Poterie de Safi", "city": "Safi" },
  "exportEligible": true,
  "ratingAverage": 0,
  "ratingCount": 0
}
```

## A guide

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | The guide's id |
| `firstName` | string | no | First name |
| `lastName` | string | no | Last name |
| `bio` | string | yes | Presentation |
| `city` | string | yes | City |
| `languages` | string array | no | Languages spoken |
| `specialties` | string array | no | Specialties |
| `yearsOfExperience` | integer | yes | Years of experience |
| `privateTour` | object | yes | The private tour by the hour; `null` when the guide offers none |
| `privateTour.pricePerHour` | integer | no | Price of one hour, in centimes, for the whole group |
| `privateTour.currency` | string | no | Always `MAD` |
| `privateTour.minHours` | integer | no | Shortest tour, in hours |
| `privateTour.maxHours` | integer | no | Longest tour, in hours |
| `privateTour.minNoticeHours` | integer | no | How long before the start a booking must be made, in hours |
| `ratingAverage` | number | no | Average of the visible reviews, one decimal; `0` when there is none |
| `ratingCount` | integer | no | Number of visible reviews |

```json
{
  "id": "5eed00040000000000000001",
  "firstName": "Hassan",
  "lastName": "Idrissi",
  "bio": "Guide officiel, médina et cuisine marocaine.",
  "city": "Marrakech",
  "languages": ["fr", "en", "ar"],
  "specialties": ["Médina", "Gastronomie"],
  "yearsOfExperience": 12,
  "privateTour": { "pricePerHour": 25000, "currency": "MAD", "minHours": 2, "maxHours": 6, "minNoticeHours": 24 },
  "ratingAverage": 0,
  "ratingCount": 0
}
```

## A review

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | Its id |
| `rating` | integer | no | 1 to 5 |
| `comment` | string | yes | The comment |
| `authorName` | string | yes | First name and initial ("Sophie M."); `null` once the author closed their account |
| `createdAt` | string (UTC time) | no | When it was first written |
| `updatedAt` | string (UTC time) | no | When it was last changed |

```json
{
  "id": "6b2e446630a1b2a0d4b9fe18",
  "rating": 5,
  "comment": "Hassan connaît chaque ruelle.",
  "authorName": "Sophie M.",
  "createdAt": "2026-12-25T10:24:38.481Z",
  "updatedAt": "2026-12-25T10:24:38.481Z"
}
```

## Endpoints

| Endpoint | What it does |
|---|---|
| [`GET /api/public/artisans`](#get-apipublicartisans) | The artisans on the marketplace. |
| [`GET /api/public/artisans/{id}`](#get-apipublicartisansid) | One artisan's page. |
| [`GET /api/public/artisans/{id}/reviews`](#get-apipublicartisansidreviews) | The visible reviews of an artisan. |
| [`GET /api/public/guides`](#get-apipublicguides) | The guides on the marketplace. |
| [`GET /api/public/guides/{id}`](#get-apipublicguidesid) | One guide's page. |
| [`GET /api/public/guides/{id}/reviews`](#get-apipublicguidesidreviews) | The visible reviews of a guide. |

### `GET /api/public/artisans`

The artisans on the marketplace.

| | |
|---|---|
| Who may call it | Anyone, signed in or not |
| Authentication | None |
| Rate limit | 300 calls a minute per internet address, all the public lists, searches and slots together ([basics.md](basics.md#limits)) |
| Side effects | None |

**Query parameters**

| Name | Type | Required | Default | Allowed values / limits | Meaning |
|---|---|---|---|---|---|
| `city` | string | no | none | the whole name, without case | One city |
| `craftCategory` | string | no | none | the whole text, without case | One craft |
| `cooperativeId` | string | no | none | a cooperative's id | One cooperative's artisans |
| `page` | integer | no | 1 | ≥ 1 | Page number |
| `limit` | integer | no | 20 | 1 to 100 | Entries per page |

**Example request**

```http
GET /api/public/artisans?city=safi&limit=1 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[]` | object | no | One entry of the list: [an artisan](#an-artisan) |
| `meta` | object | no | Paging: `total`, `page`, `limit`, `pages` ([basics.md](basics.md)) |

```json
{
  "success": true,
  "data": [
    {
      "id": "5eed00030000000000000001",
      "firstName": "Fatima",
      "lastName": "Zahra",
      "craftCategory": "Poterie",
      "bio": "Potière depuis vingt ans, émaux traditionnels de Safi.",
      "city": "Safi",
      "cooperative": { "id": "5eed00070000000000000001", "name": "Coopérative Poterie de Safi", "city": "Safi" },
      "exportEligible": true,
      "ratingAverage": 0,
      "ratingCount": 0
    }
  ],
  "meta": { "total": 1, "page": 1, "limit": 1, "pages": 1 }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | `page` is below 1, or `limit` is not 1 to 100 | A bug in the app: show a generic error |
| 400 | `REQUEST_MALFORMED` | A query parameter has the wrong type or an unknown value | A generic error: it is a bug in the app |
| 429 | `RATE_LIMITED` | Too many lists and searches from this internet address | Say how long to wait, from `details.retryAfterSeconds` ([basics.md](basics.md#limits)) |

**Paging and sorting:** paged; best rated first, then newest.

### `GET /api/public/artisans/{id}`

One artisan's page.

| | |
|---|---|
| Who may call it | Anyone, signed in or not |
| Authentication | None |
| Rate limit | None |
| Side effects | None |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The artisan |

**Example request**

```http
GET /api/public/artisans/5eed00030000000000000001 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [an artisan](#an-artisan) |

```json
{
  "success": true,
  "data": {
    "id": "5eed00030000000000000001",
    "firstName": "Fatima",
    "lastName": "Zahra",
    "craftCategory": "Poterie",
    "bio": "Potière depuis vingt ans, émaux traditionnels de Safi.",
    "city": "Safi",
    "cooperative": { "id": "5eed00070000000000000001", "name": "Coopérative Poterie de Safi", "city": "Safi" },
    "exportEligible": true,
    "ratingAverage": 0,
    "ratingCount": 0
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 404 | `NOT_FOUND` | Unknown, or not on the marketplace any more (suspended, closed or not listed) | A real "not found" page (HTTP 404 from the server page) |

**Paging and sorting:** not a list.

### `GET /api/public/artisans/{id}/reviews`

The visible reviews of an artisan.

| | |
|---|---|
| Who may call it | Anyone, signed in or not |
| Authentication | None |
| Rate limit | 300 calls a minute per internet address, all the public lists, searches and slots together ([basics.md](basics.md#limits)) |
| Side effects | None |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The artisan |

**Query parameters**

| Name | Type | Required | Default | Allowed values / limits | Meaning |
|---|---|---|---|---|---|
| `sort` | string | no | `newest` | `newest`, `rating_desc`, `rating_asc` | Order |
| `page` | integer | no | 1 | ≥ 1 | Page number |
| `limit` | integer | no | 20 | 1 to 100 | Entries per page |

**Example request**

```http
GET /api/public/artisans/5eed00030000000000000001/reviews HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[]` | object | no | One entry of the list: [a review](#a-review) |
| `meta` | object | no | Paging: `total`, `page`, `limit`, `pages` ([basics.md](basics.md)) |

```json
{
  "success": true,
  "data": [],
  "meta": { "total": 0, "page": 1, "limit": 20, "pages": 0 }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `REQUEST_MALFORMED` | A query parameter has the wrong type or an unknown value | A generic error: it is a bug in the app |
| 400 | `VALIDATION_ERROR` | `sort` is not one of the values, or the paging is out of range | A bug in the app: show a generic error |
| 404 | `NOT_FOUND` | Unknown, or not on the marketplace any more (suspended, closed or not listed) | A real "not found" page (HTTP 404 from the server page) |
| 429 | `RATE_LIMITED` | Too many lists and searches from this internet address | Say how long to wait, from `details.retryAfterSeconds` ([basics.md](basics.md#limits)) |

**Paging and sorting:** paged with `page` and `limit`; newest first.

### `GET /api/public/guides`

The guides on the marketplace.

| | |
|---|---|
| Who may call it | Anyone, signed in or not |
| Authentication | None |
| Rate limit | 300 calls a minute per internet address, all the public lists, searches and slots together ([basics.md](basics.md#limits)) |
| Side effects | None |

**Query parameters**

| Name | Type | Required | Default | Allowed values / limits | Meaning |
|---|---|---|---|---|---|
| `city` | string | no | none | the whole name, without case | One city |
| `language` | string | no | none | a tag like `en` | Guides who speak it |
| `page` | integer | no | 1 | ≥ 1 | Page number |
| `limit` | integer | no | 20 | 1 to 100 | Entries per page |

**Example request**

```http
GET /api/public/guides?language=en&limit=1 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[]` | object | no | One entry of the list: [a guide](#a-guide) |
| `meta` | object | no | Paging: `total`, `page`, `limit`, `pages` ([basics.md](basics.md)) |

```json
{
  "success": true,
  "data": [
    {
      "id": "5eed00040000000000000001",
      "firstName": "Hassan",
      "lastName": "Idrissi",
      "bio": "Guide officiel, médina et cuisine marocaine.",
      "city": "Marrakech",
      "languages": ["fr", "en", "ar"],
      "specialties": ["Médina", "Gastronomie"],
      "yearsOfExperience": 12,
      "privateTour": {
        "pricePerHour": 25000,
        "currency": "MAD",
        "minHours": 2,
        "maxHours": 6,
        "minNoticeHours": 24
      },
      "ratingAverage": 0,
      "ratingCount": 0
    }
  ],
  "meta": { "total": 1, "page": 1, "limit": 1, "pages": 1 }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | `page` is below 1, or `limit` is not 1 to 100 | A bug in the app: show a generic error |
| 400 | `REQUEST_MALFORMED` | A query parameter has the wrong type or an unknown value | A generic error: it is a bug in the app |
| 429 | `RATE_LIMITED` | Too many lists and searches from this internet address | Say how long to wait, from `details.retryAfterSeconds` ([basics.md](basics.md#limits)) |

**Paging and sorting:** paged; best rated first, then newest.

### `GET /api/public/guides/{id}`

One guide's page.

| | |
|---|---|
| Who may call it | Anyone, signed in or not |
| Authentication | None |
| Rate limit | None |
| Side effects | None |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The guide |

**Example request**

```http
GET /api/public/guides/5eed00040000000000000001 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a guide](#a-guide) |

```json
{
  "success": true,
  "data": {
    "id": "5eed00040000000000000001",
    "firstName": "Hassan",
    "lastName": "Idrissi",
    "bio": "Guide officiel, médina et cuisine marocaine.",
    "city": "Marrakech",
    "languages": ["fr", "en", "ar"],
    "specialties": ["Médina", "Gastronomie"],
    "yearsOfExperience": 12,
    "privateTour": { "pricePerHour": 25000, "currency": "MAD", "minHours": 2, "maxHours": 6, "minNoticeHours": 24 },
    "ratingAverage": 0,
    "ratingCount": 0
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 404 | `NOT_FOUND` | Unknown, or not on the marketplace any more (suspended, closed or not listed) | A real "not found" page (HTTP 404 from the server page) |

**Paging and sorting:** not a list.

### `GET /api/public/guides/{id}/reviews`

The visible reviews of a guide.

| | |
|---|---|
| Who may call it | Anyone, signed in or not |
| Authentication | None |
| Rate limit | 300 calls a minute per internet address, all the public lists, searches and slots together ([basics.md](basics.md#limits)) |
| Side effects | None |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The guide |

**Query parameters**

| Name | Type | Required | Default | Allowed values / limits | Meaning |
|---|---|---|---|---|---|
| `sort` | string | no | `newest` | `newest`, `rating_desc`, `rating_asc` | Order |
| `page` | integer | no | 1 | ≥ 1 | Page number |
| `limit` | integer | no | 20 | 1 to 100 | Entries per page |

**Example request**

```http
GET /api/public/guides/5eed00040000000000000001/reviews HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[]` | object | no | One entry of the list: [a review](#a-review) |
| `meta` | object | no | Paging: `total`, `page`, `limit`, `pages` ([basics.md](basics.md)) |

```json
{
  "success": true,
  "data": [
    {
      "id": "6b2e446630a1b2a0d4b9fe18",
      "rating": 5,
      "comment": "Hassan connaît chaque ruelle.",
      "authorName": "Sophie M.",
      "createdAt": "2026-12-25T10:24:38.481Z",
      "updatedAt": "2026-12-25T10:24:38.481Z"
    }
  ],
  "meta": { "total": 1, "page": 1, "limit": 20, "pages": 1 }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `REQUEST_MALFORMED` | A query parameter has the wrong type or an unknown value | A generic error: it is a bug in the app |
| 400 | `VALIDATION_ERROR` | `sort` is not one of the values, or the paging is out of range | A bug in the app: show a generic error |
| 404 | `NOT_FOUND` | Unknown, or not on the marketplace any more (suspended, closed or not listed) | A real "not found" page (HTTP 404 from the server page) |
| 429 | `RATE_LIMITED` | Too many lists and searches from this internet address | Say how long to wait, from `details.retryAfterSeconds` ([basics.md](basics.md#limits)) |

**Paging and sorting:** paged with `page` and `limit`; newest first.

## What the frontend must build

- **Screens:** two lists, two pages, the review list on each page.
- **States:** loading, empty, error (with a retry), success; no result, no review yet (`ratingCount` is `0`: say "New", not "0 stars").
- **Translation keys** (every language of the app: landing and partner-dash fr, en, ar;
  admin-dash fr, en): the shared error texts of [basics.md](basics.md), and the texts of the
  screens. Suggested names: `PROVIDER.ERROR.<CODE>` and `PROVIDER.<KEY>`.
- **Rules to respect:** an author without a name shows as "A former client".

## What changed for existing screens

Nothing: this document describes the API as it already is.
