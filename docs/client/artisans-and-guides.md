# Artisans and guides

> For: the landing site (visitors and clients). Added 2026-12-25 (P1.0), last changed 2026-12-29 (P4.3).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

Visitors browse the artisans and the guides, open their pages and read what clients say about them.
Enabled artisans are listed; guides are listed while they are certified and available. Both lists show
the best rated first. Contact details are never shown.

**Screens that need it:** artisan list and page, guide list and page.

## The flow

1. The visitor opens a list → [`GET /api/public/artisans`](#get-apipublicartisans) or [`GET /api/public/guides`](#get-apipublicguides), and what they can filter by → [`GET /api/public/artisans/filters`](#get-apipublicartisansfilters) or [`GET /api/public/guides/filters`](#get-apipublicguidesfilters). The filters are in the page's address.
2. They open a page → [`GET /api/public/artisans/{id}`](#get-apipublicartisansid) or [`GET /api/public/guides/{id}`](#get-apipublicguidesid); a `404` is a real "not found" page.
3. The page shows the reviews → [`GET /api/public/artisans/{id}/reviews`](#get-apipublicartisansidreviews) or [`GET /api/public/guides/{id}/reviews`](#get-apipublicguidesidreviews).
4. An artisan's pieces are in [products.md](products.md), a guide's experiences in [experiences.md](experiences.md); a guide's private tour is booked by the hour ([bookings.md](bookings.md)).

## An artisan

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | The artisan's id |
| `firstName` | string | no | First name |
| `lastName` | string | no | Last name |
| `craftCategory` | string | no | The craft: a code of [the crafts](#the-crafts) |
| `bio` | string | yes | Presentation |
| `city` | string | yes | City |
| `cooperative` | object | yes | The cooperative; `null` when independent |
| `cooperative.id` | string | no | Its id |
| `cooperative.name` | string | no | Name |
| `cooperative.city` | string | yes | City |
| `cooperative.hasPage` | boolean | no | `true`: it has [a page](cooperatives.md) to link to |
| `exportEligible` | boolean | no | Whether they ship abroad |
| `ratingAverage` | number | no | Average of the visible reviews, one decimal; `0` when there is none |
| `ratingCount` | integer | no | Number of visible reviews |
| `visitPoint` | object | yes | Where travellers may come: the workshop. `null` when there is none, or when it is not shown |
| `visitPoint.latitude`, `visitPoint.longitude` | number | no | The point, in degrees |
| `visitPoint.directions` | string | yes | How to find the door |
| `visitPoint.hours` | string | yes | When someone is there, in the person's own words |

```json
{
  "id": "5eed00030000000000000001",
  "firstName": "Fatima",
  "lastName": "Zahra",
  "craftCategory": "POTTERY",
  "bio": "Potière depuis vingt ans, émaux traditionnels de Safi.",
  "city": "Safi",
  "cooperative": { "id": "5eed00070000000000000001", "name": "Coopérative Poterie de Safi", "city": "Safi" },
  "exportEligible": true,
  "ratingAverage": 0,
  "ratingCount": 0,
  "visitPoint": { "latitude": 34.0617, "longitude": -4.984, "directions": "Porte bleue, à côté du four", "hours": null }
}
```

## The crafts

An artisan has one craft, a code of this list. It is not a product category: a craft is what the person does.
Show the code in the reader's language; these texts are suggestions.

| Code | English | French | Arabic |
|---|---|---|---|
| `CARPETS` | Carpets and rugs | Tapis | الزرابي |
| `WEAVING` | Weaving | Tissage | النسيج |
| `EMBROIDERY` | Embroidery | Broderie | التطريز |
| `POTTERY` | Pottery and ceramics | Poterie et céramique | الفخار والخزف |
| `ZELLIGE` | Zellige | Zellige | الزليج |
| `LEATHERWORK` | Leatherwork | Maroquinerie | الصناعة الجلدية |
| `JEWELRY` | Jewelry | Bijouterie | صياغة المجوهرات |
| `WOODWORK` | Woodwork | Menuiserie | النجارة |
| `METALWORK` | Metalwork | Dinanderie et ferronnerie | الصناعة المعدنية |
| `BASKETRY` | Basketry | Vannerie | صناعة السلال |
| `MUSICAL_INSTRUMENTS` | Musical instruments | Instruments de musique | الآلات الموسيقية |
| `COSMETICS` | Natural cosmetics | Cosmétiques naturels | مستحضرات التجميل الطبيعية |
| `FOOD` | Local food products | Produits du terroir | المنتجات المحلية |
| `OTHER` | Other craft | Autre métier | حرفة أخرى |

With `OTHER`, the artisan describes their work in `bio`: nothing more is asked.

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
| `visitPoint` | object | yes | Where travellers may come: the meeting point. `null` when there is none, or when it is not shown |
| `visitPoint.latitude`, `visitPoint.longitude` | number | no | The point, in degrees |
| `visitPoint.directions` | string | yes | How to find the door |
| `visitPoint.hours` | string | yes | When someone is there, in the person's own words |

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
  "ratingCount": 0,
  "visitPoint": { "latitude": 34.0617, "longitude": -4.984, "directions": "Porte bleue, à côté du four", "hours": null }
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
| [`GET /api/public/artisans/filters`](#get-apipublicartisansfilters) | The cities, crafts and cooperatives to filter by. |
| [`GET /api/public/artisans/{id}`](#get-apipublicartisansid) | One artisan's page. |
| [`GET /api/public/artisans/{id}/reviews`](#get-apipublicartisansidreviews) | The visible reviews of an artisan. |
| [`GET /api/public/guides`](#get-apipublicguides) | The guides on the marketplace. |
| [`GET /api/public/guides/filters`](#get-apipublicguidesfilters) | The cities and languages to filter by. |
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
| `city` | string | no | none | the whole name; case, accents, spaces and punctuation do not count | One city: `fes` finds "Fès" |
| `craftCategory` | string | no | none | a code of [the crafts](#the-crafts), exactly; empty: no filter | One craft |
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
      "craftCategory": "POTTERY",
      "bio": "Potière depuis vingt ans, émaux traditionnels de Safi.",
      "city": "Safi",
      "cooperative": { "id": "5eed00070000000000000001", "name": "Coopérative Poterie de Safi", "city": "Safi" },
      "exportEligible": true,
      "ratingAverage": 0,
      "ratingCount": 0,
      "visitPoint": { "latitude": 34.0617, "longitude": -4.984, "directions": "Porte bleue, à côté du four", "hours": null }
    }
  ],
  "meta": { "total": 1, "page": 1, "limit": 1, "pages": 1 }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | `page` is below 1, or `limit` is not 1 to 100 | A bug in the app: show a generic error |
| 400 | `REQUEST_MALFORMED` | A query parameter has the wrong type or an unknown value, such as a craft that is not one of the 14 codes | A generic error: it is a bug in the app, which checks the craft of an old address first |
| 429 | `RATE_LIMITED` | Too many lists and searches from this internet address | Say how long to wait, from `details.retryAfterSeconds` ([basics.md](basics.md#limits)) |

**Paging and sorting:** paged; best rated first, then newest. `meta.total` is the number of results to show.

### `GET /api/public/artisans/filters`

The cities, crafts and cooperatives to filter by.

| | |
|---|---|
| Who may call it | Anyone, signed in or not |
| Authentication | None |
| Rate limit | 300 calls a minute per internet address, all the public lists, searches and slots together ([basics.md](basics.md#limits)) |
| Side effects | None |

No parameters. Each list holds only what visitors can find now, so no choice leads to an empty list on its own.
Two filters together may still find nothing.

**Example request**

```http
GET /api/public/artisans/filters HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data.cities[].value` | string | no | A city: send it as `city` |
| `data.cities[].count` | integer | no | How many results it gives, with no other filter |
| `data.crafts[].value` | string | no | A craft that somebody practises, a code of [the crafts](#the-crafts): show it translated, send it as `craftCategory` |
| `data.crafts[].count` | integer | no | How many results it gives, with no other filter |
| `data.cooperatives[].id` | string | no | A cooperative: send it as `cooperativeId` |
| `data.cooperatives[].name` | string | no | Its name |
| `data.cooperatives[].count` | integer | no | How many results it gives, with no other filter |

```json
{
  "success": true,
  "data": {
    "cities": [
      { "value": "Fès", "count": 1 },
      { "value": "Safi", "count": 1 },
      { "value": "Taznakht", "count": 1 }
    ],
    "crafts": [
      { "value": "LEATHERWORK", "count": 1 },
      { "value": "POTTERY", "count": 1 },
      { "value": "WEAVING", "count": 1 }
    ],
    "cooperatives": [
      { "id": "5eed00070000000000000002", "name": "Coopérative de Tissage de Taznakht", "count": 1 },
      { "id": "5eed00070000000000000001", "name": "Coopérative Poterie de Safi", "count": 1 }
    ]
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 429 | `RATE_LIMITED` | Too many lists and searches from this internet address | Hide the filter lists, keep the page, and try again later |

**Paging and sorting:** not paged. Cities and cooperatives are in alphabetical order, crafts in the order of their codes: sort them again by their translation. People typed the cities: the same one written with other capitals, accents, spaces or punctuation is one choice, shown as most of them write it.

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
    "craftCategory": "POTTERY",
    "bio": "Potière depuis vingt ans, émaux traditionnels de Safi.",
    "city": "Safi",
    "cooperative": { "id": "5eed00070000000000000001", "name": "Coopérative Poterie de Safi", "city": "Safi" },
    "exportEligible": true,
    "ratingAverage": 0,
    "ratingCount": 0,
    "visitPoint": { "latitude": 34.0617, "longitude": -4.984, "directions": "Porte bleue, à côté du four", "hours": null }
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
| `city` | string | no | none | the whole name; case, accents, spaces and punctuation do not count | One city: `fes` finds "Fès" |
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
      "ratingCount": 0,
      "visitPoint": { "latitude": 34.0617, "longitude": -4.984, "directions": "Porte bleue, à côté du four", "hours": null }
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

**Paging and sorting:** paged; best rated first, then newest. `meta.total` is the number of results to show.

### `GET /api/public/guides/filters`

The cities and languages to filter by.

| | |
|---|---|
| Who may call it | Anyone, signed in or not |
| Authentication | None |
| Rate limit | 300 calls a minute per internet address, all the public lists, searches and slots together ([basics.md](basics.md#limits)) |
| Side effects | None |

No parameters. Each list holds only what visitors can find now, so no choice leads to an empty list on its own.
Two filters together may still find nothing.

**Example request**

```http
GET /api/public/guides/filters HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data.cities[].value` | string | no | A city: send it as `city` |
| `data.cities[].count` | integer | no | How many results it gives, with no other filter |
| `data.languages[].value` | string | no | A language tag: send it as `language` |
| `data.languages[].count` | integer | no | How many results it gives, with no other filter |

```json
{
  "success": true,
  "data": {
    "cities": [
      { "value": "Fès", "count": 1 },
      { "value": "Marrakech", "count": 1 }
    ],
    "languages": [
      { "value": "ar", "count": 2 },
      { "value": "en", "count": 1 },
      { "value": "es", "count": 1 },
      { "value": "fr", "count": 2 }
    ]
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 429 | `RATE_LIMITED` | Too many lists and searches from this internet address | Hide the filter lists, keep the page, and try again later |

**Paging and sorting:** not paged. Cities are in alphabetical order; sort languages by their translated name. People typed these texts: the same one written with other capitals, accents, spaces or punctuation is one choice, shown as most of them write it.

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
    "ratingCount": 0,
    "visitPoint": { "latitude": 34.0617, "longitude": -4.984, "directions": "Porte bleue, à côté du four", "hours": null }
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
- **Filters:** artisans by city, craft and cooperative; guides by city and language; all in the page's address, with a "clear filters" button and the number of results. An address may hold a value that nobody has any more: keep it shown as chosen, with no result.
- **States:** loading, empty, error (with a retry), success; no result, no review yet (`ratingCount` is `0`: say "New", not "0 stars").
- **Translation keys** (every language of the app: landing and partner-dash fr, en, ar;
  admin-dash fr, en): the shared error texts of [basics.md](basics.md), and the texts of the
  screens. Suggested names: `PROVIDER.ERROR.<CODE>` and `PROVIDER.<KEY>`.
  The 14 [crafts](#the-crafts) in fr, en and ar.
- **Rules to respect:** an address of the site may still hold an old craft (`Poterie`): the API answers `400 REQUEST_MALFORMED`, so leave out of the call a craft that is not one of the 14 codes; an author without a name shows as "A former client".

## What changed for existing screens

**Since P4.3 (2026-12-29), `craftCategory` is a code**, no longer the text the artisan typed. To change: show its translation on
the artisan's page (also in `jobTitle` of its JSON-LD, or search engines read `POTTERY`), in the favorites and in the craft filter; send the code to filter. A text that is not a code is refused.

Since P2.8 (2026-12-28), `city` ignores accents too, and two routes give the choices of the filters.
